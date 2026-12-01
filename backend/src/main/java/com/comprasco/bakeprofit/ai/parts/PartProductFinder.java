package com.comprasco.bakeprofit.ai.parts;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

import com.comprasco.bakeprofit.ai.context.CatalogContextLoader;
import com.comprasco.bakeprofit.ai.text.SearchText;
import com.comprasco.bakeprofit.catalog.dto.ProductReferenceRow;
import com.comprasco.bakeprofit.catalog.repository.ProductRepository;
import com.comprasco.bakeprofit.catalog.util.ManufacturerReference;
import com.comprasco.bakeprofit.price.dto.CatalogOfferRow;
import com.comprasco.bakeprofit.price.repository.PriceRepository;

/**
 * Busca en el catálogo de Repuestos las piezas que pidió el usuario y las ordena.
 *
 * <p>
 * La búsqueda y el orden los hace el backend, no la IA:
 * </p>
 * <ol>
 * <li>Si el usuario dio una referencia, primero los productos con esa referencia del fabricante.</li>
 * <li>Luego, por cada término de la pieza (del más específico al más general): primero con el modelo
 * del vehículo en el nombre y después sin él, hasta juntar suficientes candidatos.</li>
 * <li>Orden: referencia exacta, luego si el nombre menciona el modelo, la marca y el año del
 * vehículo, luego el término más específico y, al final, el precio más bajo.</li>
 * </ol>
 *
 * <p>
 * Que el nombre mencione el vehículo NO es una verificación de compatibilidad: solo dice qué dice la
 * tienda. La respuesta siempre lleva el aviso de {@link PartsSection#DISCLAIMER}.
 * </p>
 */
@Component
public class PartProductFinder {

    /** Opciones que se muestran. */
    static final int MAX_OPTIONS = 5;
    /** Candidatos que se ordenan antes de elegir. */
    static final int MAX_CANDIDATES = 60;

    private static final int REFERENCE_WEIGHT = 100;
    private static final int MODEL_WEIGHT = 10;
    private static final int MAKE_WEIGHT = 3;
    private static final int YEAR_WEIGHT = 2;
    /** Rango de años en el nombre: "2012-2016", "2012 a 2016", "12/16" no (ambiguo). */
    private static final Pattern YEAR_RANGE = Pattern.compile("\\b((?:19|20)\\d{2})\\s*(?:-|a|al|/)\\s*((?:19|20)\\d{2})\\b");

    private final PartCatalogSearch search;
    private final PriceRepository priceRepository;
    private final ProductRepository productRepository;

    public PartProductFinder(PartCatalogSearch search, PriceRepository priceRepository,
            ProductRepository productRepository) {
        this.search = search;
        this.priceRepository = priceRepository;
        this.productRepository = productRepository;
    }

    /** Precio de una tienda. */
    public record StoreOffer(String store, BigDecimal price, String url) {
    }

    /**
     * Una pieza del catálogo con sus precios, del más barato al más caro.
     *
     * @param referenceMatch tiene la referencia que escribió el usuario
     * @param vehicleMatch   el nombre menciona el modelo (o la marca, si no dio modelo) del vehículo
     */
    public record PartOption(Long productId, String name, String brand, String reference,
            boolean referenceMatch, boolean vehicleMatch, List<StoreOffer> offers) {

        public StoreOffer cheapest() {
            return offers.getFirst();
        }
    }

    public List<PartOption> find(PartRequest request) {
        String reference = request.hasReference() ? ManufacturerReference.normalize(request.reference()) : "";
        Set<Long> referenceIds = new LinkedHashSet<>(search.byReference(reference, MAX_CANDIDATES));
        Set<Long> ids = new LinkedHashSet<>(referenceIds);

        List<String> modelWords = words(request.model());
        for (String term : request.searchTerms()) {
            if (ids.size() >= MAX_CANDIDATES) {
                break;
            }
            List<String> termWords = words(term);
            if (!modelWords.isEmpty()) {
                ids.addAll(search.byName(concat(termWords, modelWords), MAX_CANDIDATES));
            }
            ids.addAll(search.byName(termWords, MAX_CANDIDATES));
        }
        if (ids.isEmpty()) {
            return List.of();
        }

        Map<Long, List<CatalogOfferRow>> offers = new LinkedHashMap<>();
        for (CatalogOfferRow row : priceRepository.findCatalogOffersByProductIds(ids)) {
            offers.computeIfAbsent(row.productId(), k -> new ArrayList<>()).add(row);
        }
        Map<Long, String> references = new LinkedHashMap<>();
        for (ProductReferenceRow row : productRepository.findManufacturerRefsByIds(ids)) {
            references.put(row.productId(), row.manufacturerRef());
        }

        record Scored(PartOption option, int score) {
        }
        return ids.stream()
                .filter(offers::containsKey)
                .map(id -> {
                    List<CatalogOfferRow> rows = offers.get(id);
                    PartOption option = toOption(id, rows, references.get(id), referenceIds.contains(id), request);
                    return new Scored(option, score(option, request));
                })
                .sorted(Comparator.comparingInt((Scored s) -> -s.score())
                    .thenComparing(Comparator.comparing(
                        (Scored s) -> s.option().cheapest().price())))
                .limit(MAX_OPTIONS)
                .map(Scored::option)
                .toList();
    }

    static PartOption toOption(Long id, List<CatalogOfferRow> rows, String reference, boolean referenceMatch,
            PartRequest request) {
        CatalogOfferRow first = rows.getFirst();
        List<StoreOffer> storeOffers = rows.stream()
                .sorted(Comparator.comparing(CatalogOfferRow::value))
                .map(r -> new StoreOffer(r.storeName(), r.value(), CatalogContextLoader.safeUrl(r.productUrl())))
                .toList();
        String text = padded(first.productName() + " " + (first.brandName() == null ? "" : first.brandName()));
        return new PartOption(id, first.productName(), first.brandName(), reference, referenceMatch,
                mentionsVehicle(text, request), storeOffers);
    }

    /** ¿El nombre menciona el modelo? Si el usuario no dio modelo, basta con la marca del vehículo. */
    static boolean mentionsVehicle(String paddedText, PartRequest request) {
        if (!request.model().isBlank()) {
            return SearchText.containsWords(paddedText, SearchText.normalize(request.model()));
        }
        return !request.make().isBlank() && SearchText.containsWords(paddedText, SearchText.normalize(request.make()));
    }

    static int score(PartOption option, PartRequest request) {
        String text = padded(option.name() + " " + (option.brand() == null ? "" : option.brand()));
        int score = option.referenceMatch() ? REFERENCE_WEIGHT : 0;
        if (!request.model().isBlank() && SearchText.containsWords(text, SearchText.normalize(request.model()))) {
            score += MODEL_WEIGHT;
        }
        if (!request.make().isBlank() && SearchText.containsWords(text, SearchText.normalize(request.make()))) {
            score += MAKE_WEIGHT;
        }
        if (request.year() > 0 && mentionsYear(option.name(), request.year())) {
            score += YEAR_WEIGHT;
        }
        // El término más específico que coincide: el primero vale más
        List<String> terms = request.searchTerms();
        for (int i = 0; i < terms.size(); i++) {
            if (SearchText.containsWords(text, terms.get(i))) {
                score += terms.size() - i;
                break;
            }
        }
        return score;
    }

    /** El año aparece tal cual o dentro de un rango ("2012-2016"). */
    static boolean mentionsYear(String name, int year) {
        String text = name == null ? "" : name;
        if (padded(text).contains(" " + year + " ")) {
            return true;
        }
        Matcher range = YEAR_RANGE.matcher(text.toLowerCase(java.util.Locale.ROOT));
        while (range.find()) {
            int from = Integer.parseInt(range.group(1));
            int to = Integer.parseInt(range.group(2));
            if (from <= year && year <= to) {
                return true;
            }
        }
        return false;
    }

    private static String padded(String text) {
        return " " + SearchText.normalize(text) + " ";
    }

    private static List<String> words(String text) {
        String normalized = SearchText.normalize(text);
        return normalized.isEmpty() ? List.of() : Arrays.asList(normalized.split(" "));
    }

    private static List<String> concat(List<String> a, List<String> b) {
        List<String> all = new ArrayList<>(a);
        all.addAll(b);
        return all;
    }
}
