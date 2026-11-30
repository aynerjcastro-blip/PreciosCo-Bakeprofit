package com.comprasco.bakeprofit.catalog.service;

import com.comprasco.bakeprofit.auth.exception.InactiveParentException;
import com.comprasco.bakeprofit.catalog.dto.BestSavingsGroup;
import com.comprasco.bakeprofit.catalog.dto.BestSavingsItem;
import com.comprasco.bakeprofit.catalog.dto.ProductRequest;
import com.comprasco.bakeprofit.catalog.dto.ProductResponse;
import com.comprasco.bakeprofit.catalog.dto.ProductSearchCriteria;
import com.comprasco.bakeprofit.catalog.dto.ProductSort;
import com.comprasco.bakeprofit.catalog.entity.Brand;
import com.comprasco.bakeprofit.catalog.entity.Category;
import com.comprasco.bakeprofit.catalog.entity.Product;
import com.comprasco.bakeprofit.catalog.exception.CategoryNotFoundException;
import com.comprasco.bakeprofit.catalog.exception.InvalidCategoryHierarchyException;
import com.comprasco.bakeprofit.catalog.exception.InvalidSearchFilterException;
import com.comprasco.bakeprofit.catalog.exception.InvalidProductIdentityException;
import com.comprasco.bakeprofit.catalog.exception.ProductAlreadyExistsException;
import com.comprasco.bakeprofit.catalog.exception.ProductNotFoundException;
import com.comprasco.bakeprofit.catalog.repository.BestSavingsRepository;
import com.comprasco.bakeprofit.catalog.repository.ProductRepository;
import com.comprasco.bakeprofit.catalog.repository.ProductSpecifications;
import com.comprasco.bakeprofit.catalog.util.Gtin;
import com.comprasco.bakeprofit.catalog.util.ManufacturerReference;
import com.comprasco.bakeprofit.price.dto.ProductImage;
import com.comprasco.bakeprofit.price.dto.ProductOffer;
import com.comprasco.bakeprofit.price.repository.PriceRepository;
import com.comprasco.bakeprofit.store.service.StoreService;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PagedModel;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@Transactional(readOnly = true)
public class ProductService {

    private static final String CONTENT_PAIR_MESSAGE = "El contenido neto y la unidad base van juntos: envía los dos o ninguno.";
    private static final String REFERENCE_WITHOUT_BRAND_MESSAGE = "La referencia del fabricante exige una marca.";
    private static final String EMPTY_REFERENCE_MESSAGE = "La referencia del fabricante debe tener al menos una letra o un número.";
    private static final String DUPLICATE_EAN_MESSAGE = "Ya existe un producto con el EAN %s: '%s'.";
    private static final String DUPLICATE_REFERENCE_MESSAGE = "Ya existe un producto de la marca '%s' con la referencia '%s'.";
    private static final String DUPLICATE_IDENTITY_MESSAGE = "Ya existe un producto con el mismo EAN o con la misma marca y referencia del fabricante.";

    // Restricciones de identidad del script: solo su violación es un producto
    // repetido (409)
    private static final String UQ_PRODUCTS_EAN = "uq_products_ean";
    private static final String UQ_PRODUCTS_BRAND_REF = "uq_products_brand_ref";
    private static final Set<String> IDENTITY_CONSTRAINTS = Set.of(UQ_PRODUCTS_EAN, UQ_PRODUCTS_BRAND_REF);
    // Respaldo si Hibernate no extrae el nombre: SQLState unique_violation y nombre
    // entre comillas
    private static final String UNIQUE_VIOLATION_SQLSTATE = "23505";
    private static final Pattern CONSTRAINT_IN_MESSAGE = Pattern.compile("constraint \"([^\"]+)\"");

    /**
     * Tamaño máximo de una página de la búsqueda (el mismo límite que las
     * opiniones).
     */
    public static final int MAX_PAGE_SIZE = 50;

    /**
     * Productos por subcategoría en /best-savings: por defecto y máximo (DP-39).
     */
    public static final int DEFAULT_BEST_SAVINGS_LIMIT = 5;
    public static final int MAX_BEST_SAVINGS_LIMIT = 20;

    private static final Sort BY_NAME = Sort.by(Sort.Order.asc("name"), Sort.Order.asc("id"));
    private static final Sort BY_SAVINGS = Sort.by(
            Sort.Order.desc("savings.savingsPct"), Sort.Order.asc("name"), Sort.Order.asc("id"));

    private final ProductRepository productRepository;
    private final CategoryService categoryService;
    private final BrandService brandService;
    private final StoreService storeService;
    private final PriceRepository priceRepository;
    private final BestSavingsRepository bestSavingsRepository;

    public ProductService(ProductRepository productRepository,
            CategoryService categoryService,
            BrandService brandService,
            StoreService storeService,
            PriceRepository priceRepository,
            BestSavingsRepository bestSavingsRepository) {
        this.productRepository = productRepository;
        this.categoryService = categoryService;
        this.brandService = brandService;
        this.storeService = storeService;
        this.priceRepository = priceRepository;
        this.bestSavingsRepository = bestSavingsRepository;
    }

    public List<ProductResponse> findAll() {
        return productRepository.findAll().stream()
                .map(ProductResponse::from)
                .toList();
    }

    public Product findById(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ProductNotFoundException("Producto no encontrado con id: " + id));
    }

    public ProductResponse findByIdResponse(Long id) {
        return ProductResponse.from(findById(id));
    }

    public List<ProductResponse> findActive() {
        return productRepository.findByActiveTrue().stream()
                .map(ProductResponse::from)
                .toList();
    }

    public List<ProductResponse> findInactive() {
        return productRepository.findByActiveFalse().stream()
                .map(ProductResponse::from)
                .toList();
    }

    /**
     * Busca productos activos con los filtros de HU-06a (nombre y categoría) y
     * HU-06b
     * (tiendas y rango del precio vigente). Todos se resuelven en SQL, así que cada
     * página
     * está completa y el total es exacto.
     *
     * <p>
     * Orden: sección inexistente o que no es raíz (404) -> categoría inexistente
     * (404)
     * -> tienda inexistente o inactiva (404) -> consulta. El rango ya llega
     * validado
     * en los filtros (400).
     *
     * <p>
     * Sin {@code sort} ordena por mayor ahorro (DP-39); el usuario no lo elige
     * (DP-36).
     * El ahorro siempre se calcula con todas las tiendas activas, aunque se filtre
     * por
     * algunas. Los empates van por nombre y luego por id, para que las páginas no
     * repitan ni salten productos.
     * </p>
     * </p>
     */
    public PagedModel<ProductResponse> search(ProductSearchCriteria criteria, ProductSort sort, int page, int size) {
        if (criteria.sectionId() != null) {
            categoryService.requireActiveRoot(criteria.sectionId());
        }
        if (criteria.categoryId() != null) {
            categoryService.findById(criteria.categoryId());
        }
        storeService.requireActive(criteria.storeIds());

        Sort order = (sort == ProductSort.NAME) ? BY_NAME : BY_SAVINGS;
        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                order);

        Page<Product> found = productRepository.findAll(ProductSpecifications.matching(criteria), pageable);

        List<Long> productIds = found.getContent().stream().map(Product::getId).toList();
        Map<Long, String> images = imagesOf(productIds);
        Map<Long, List<ProductOffer>> offers = offersOf(productIds);

        return new PagedModel<>(found.map(product -> ProductResponse.from(product)
                .withImageUrl(images.get(product.getId()))
                .withOffers(offers.getOrDefault(product.getId(), List.of()))));
    }

    /**
     * Ofertas vigentes de los productos de la página, con una sola consulta (RP-04:
     * nunca una por
     * producto). Cada lista queda de la más barata a la más cara y con una sola
     * oferta por tienda:
     * si una tienda tuviera dos periodos con la misma fecha de registro, se queda
     * con el más barato,
     * para que storeCount y la lista no cuenten dos veces la misma tienda.
     */
    private Map<Long, List<ProductOffer>> offersOf(Collection<Long> productIds) {
        if (productIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, Map<Long, ProductOffer>> byProduct = new HashMap<>();
        for (ProductOffer offer : priceRepository.findCurrentOffersByProductIds(productIds)) {
            byProduct.computeIfAbsent(offer.productId(), id -> new LinkedHashMap<>())
                    .putIfAbsent(offer.storeId(), offer);
        }
        Map<Long, List<ProductOffer>> offers = new HashMap<>();
        byProduct.forEach((productId, byStore) -> offers.put(productId, List.copyOf(byStore.values())));
        return offers;
    }

    /**
     * Una foto por producto para la vista previa de la búsqueda, con una sola
     * consulta para toda
     * la página (no una por producto). Es la del precio vigente más bajo que tenga
     * foto, la
     * misma que muestra la cabecera del comparador. Un producto sin foto no aparece
     * en el mapa.
     */
    private Map<Long, String> imagesOf(Collection<Long> productIds) {
        if (productIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, String> images = new HashMap<>();
        for (ProductImage image : priceRepository.findCurrentImagesByProductIds(productIds)) {
            images.putIfAbsent(image.productId(), image.imageUrl());
        }
        return images;
    }

    /**
     * Registra un producto. Orden: categoría (404/400/409) -> identidad incoherente
     * (400)
     * -> EAN o marca + referencia repetidos (409). Todo se comprueba antes de tocar
     * la
     * entidad; el índice único de la BD es la segunda barrera.
     */
    @Transactional
    public ProductResponse create(ProductRequest request) {
        Category category = categoryService.findById(request.idCategory());

        if (category.getParent() == null) {
            throw new InvalidCategoryHierarchyException("Los productos no pueden pertencer a una categoría raíz");
        }

        if (!Boolean.TRUE.equals(category.getActive())) {
            throw new InactiveParentException(
                    "No se puede crear el producto '" + request.name() +
                            "' porque la categoría '" + category.getName() + "' está inactiva.");
        }

        ResolvedIdentity identity = prepareIdentity(request, null);

        Product product = new Product();
        product.setName(request.name());
        product.setUnit(request.unit());
        product.setCategory(category);
        applyIdentity(product, request, identity);

        return ProductResponse.from(saveUnique(product));
    }

    /**
     * Actualiza un producto. Si la petición no trae ningún campo de identidad, la
     * identidad actual se conserva: así un cliente anterior a HT-09 no borra el EAN
     * al editar el nombre. Si trae alguno, la identidad se reemplaza completa.
     */
    @Transactional
    public ProductResponse update(Long id, ProductRequest request) {
        Product product = findById(id);
        Category category = categoryService.findById(request.idCategory());

        if (category.getParent() == null) {
            throw new InvalidCategoryHierarchyException("Los productos no pueden pertencer a una categoría raíz");
        }

        if (!Boolean.TRUE.equals(category.getActive())) {
            throw new InactiveParentException(
                    "No se puede actualizar el producto '" + product.getName() +
                            "' porque la nueva categoría '" + category.getName() + "' está inactiva.");
        }

        if (carriesIdentity(request)) {
            ResolvedIdentity identity = prepareIdentity(request, id);
            applyIdentity(product, request, identity);
        }

        product.setName(request.name());
        product.setUnit(request.unit());
        product.setCategory(category);

        return ProductResponse.from(saveUnique(product));
    }

    @Transactional
    public void activateProduct(Long id) {
        Product product = findById(id);

        if (!Boolean.TRUE.equals(product.getCategory().getActive())) {
            throw new InactiveParentException(
                    "No se puede activar el producto '" + product.getName() +
                            "' porque su categoría '" + product.getCategory().getName() + "' está inactiva.");
        }

        product.setActive(true);

        productRepository.save(product);
    }

    @Transactional
    public void deactivateProduct(Long id) {
        Product product = findById(id);
        product.setActive(false);

        productRepository.save(product);
    }

    /* IDENTIDAD (HT-09) */

    /**
     * Marca resuelta y EAN ya normalizado a GTIN-14, listos para asignar al
     * producto.
     */
    private record ResolvedIdentity(Brand brand, String gtin) {
    }

    // Valida y comprueba duplicados con los datos de la petición; productId es null
    // al crear
    private ResolvedIdentity prepareIdentity(ProductRequest request, Long productId) {
        validateIdentity(request);
        String gtin = Gtin.normalize(request.ean());
        ensureUniqueEan(gtin, request.ean(), productId);
        Brand brand = resolveBrand(request.brandName());
        ensureUniqueReference(brand, request.manufacturerRef(), productId);
        return new ResolvedIdentity(brand, gtin);
    }

    private void validateIdentity(ProductRequest request) {
        if (request.ean() != null) {
            Gtin.assess(request.ean()).rejectionMessage(request.ean()).ifPresent(message -> {
                throw new InvalidProductIdentityException(message);
            });
        }
        if ((request.netContent() == null) != (request.unitBase() == null)) {
            throw new InvalidProductIdentityException(CONTENT_PAIR_MESSAGE);
        }
        if (request.manufacturerRef() == null) {
            return;
        }
        if (request.brandName() == null) {
            throw new InvalidProductIdentityException(REFERENCE_WITHOUT_BRAND_MESSAGE);
        }
        if (ManufacturerReference.normalize(request.manufacturerRef()).isEmpty()) {
            throw new InvalidProductIdentityException(EMPTY_REFERENCE_MESSAGE);
        }
    }

    // Busca por el GTIN-14 normalizado; el mensaje muestra el código tal como lo
    // envió el cliente
    private void ensureUniqueEan(String gtin, String requestedEan, Long productId) {
        if (gtin == null) {
            return;
        }
        productRepository.findByEan(gtin)
                .filter(existing -> !existing.getId().equals(productId))
                .ifPresent(existing -> {
                    throw new ProductAlreadyExistsException(
                            DUPLICATE_EAN_MESSAGE.formatted(requestedEan, existing.getName()));
                });
    }

    private void ensureUniqueReference(Brand brand, String reference, Long productId) {
        if (reference == null) {
            return;
        }
        String normalizedReference = ManufacturerReference.normalize(reference);
        boolean taken = productId == null
                ? productRepository.existsByBrandAndManufacturerRefNorm(brand, normalizedReference)
                : productRepository.existsByBrandAndManufacturerRefNormAndIdNot(brand, normalizedReference, productId);
        if (taken) {
            throw new ProductAlreadyExistsException(
                    DUPLICATE_REFERENCE_MESSAGE.formatted(brand.getName(), reference));
        }
    }

    private Brand resolveBrand(String brandName) {
        return brandName == null ? null : brandService.resolveByName(brandName);
    }

    private static void applyIdentity(Product product, ProductRequest request, ResolvedIdentity identity) {
        product.setBrand(identity.brand());
        product.setEan(identity.gtin());
        product.setNetContent(request.netContent());
        product.setUnitBase(request.unitBase());
        product.setManufacturerRef(request.manufacturerRef());
    }

    private static boolean carriesIdentity(ProductRequest request) {
        return request.brandName() != null
                || request.ean() != null
                || request.netContent() != null
                || request.unitBase() != null
                || request.manufacturerRef() != null;
    }

    private Product saveUnique(Product product) {
        try {
            return productRepository.saveAndFlush(product);
        } catch (DataIntegrityViolationException e) {
            // Dos peticiones simultáneas pasaron la pre-comprobación: gana el índice único
            // de la BD.
            // Cualquier otra violación (un CHECK, una FK) es un error de programación y no
            // se disfraza de 409
            if (violatesIdentityConstraint(e)) {
                throw new ProductAlreadyExistsException(DUPLICATE_IDENTITY_MESSAGE);
            }
            throw e;
        }
    }

    private static boolean violatesIdentityConstraint(DataIntegrityViolationException exception) {
        return violatedConstraintName(exception)
                .map(IDENTITY_CONSTRAINTS::contains)
                .orElse(false);
    }

    // Primero el nombre que extrae Hibernate; si no lo trae, el mensaje de
    // PostgreSQL de una violación única
    private static Optional<String> violatedConstraintName(DataIntegrityViolationException exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof ConstraintViolationException hibernateViolation
                    && hibernateViolation.getConstraintName() != null) {
                return Optional.of(hibernateViolation.getConstraintName());
            }
            if (cause instanceof SQLException sqlException
                    && UNIQUE_VIOLATION_SQLSTATE.equals(sqlException.getSQLState())) {
                return constraintNamedIn(sqlException.getMessage());
            }
        }
        return Optional.empty();
    }

    private static Optional<String> constraintNamedIn(String message) {
        if (message == null) {
            return Optional.empty();
        }
        Matcher matcher = CONSTRAINT_IN_MESSAGE.matcher(message);
        return matcher.find() ? Optional.of(matcher.group(1)) : Optional.empty();
    }

    /**
     * Los mejores ahorros de cada subcategoría, agrupados por sección y
     * subcategoría: lo que
     * muestra la búsqueda sin filtros (DP-39). Orden: límite fuera de rango (400)
     * -> sección
     * inexistente o que no es raíz (404) -> consulta. Sin resultados responde una
     * lista vacía.
     */
    public List<BestSavingsGroup> bestSavings(Long sectionId, int limit) {
        if (limit < 1 || limit > MAX_BEST_SAVINGS_LIMIT) {
            throw new InvalidSearchFilterException(
                    "El límite debe estar entre 1 y " + MAX_BEST_SAVINGS_LIMIT + "; llegó " + limit + ".");
        }
        if (sectionId != null) {
            requireSection(sectionId);
        }
        Map<Long, BestSavingsGroup> groups = new LinkedHashMap<>();
        for (BestSavingsRepository.Row row : bestSavingsRepository.findTopBySubcategory(sectionId, limit)) {
            groups.computeIfAbsent(row.getCategoryId(), id -> new BestSavingsGroup(
                    row.getSectionId(), row.getSectionName(), row.getCategoryId(), row.getCategoryName(),
                    new ArrayList<>()))
                    .products().add(new BestSavingsItem(row.getId(), row.getName(),
                            row.getMinPrice(), row.getMaxPrice(), row.getSavingsPct(), row.getStoreCount()));
        }
        // Inyectar imagen de producto (una consulta extra para toda la página)
        List<Long> productIds = groups.values().stream()
                .flatMap(g -> g.products().stream())
                .map(BestSavingsItem::id)
                .toList();
        Map<Long, String> images = imagesOf(productIds);
        for (BestSavingsGroup group : groups.values()) {
            group.products().replaceAll(item -> {
                String url = images.get(item.id());
                return url != null ? item.withImage(url) : item;
            });
        }

        return List.copyOf(groups.values());
    }

    // Una sección es una categoría raíz; una inexistente o una subcategoría
    // responden 404 (DP-35)
    private void requireSection(Long sectionId) {
        Category section = categoryService.findById(sectionId);
        if (section.getParent() != null) {
            throw new CategoryNotFoundException(
                    "No existe la sección con id " + sectionId + ": es una subcategoría, no una categoría raíz.");
        }
    }

}
