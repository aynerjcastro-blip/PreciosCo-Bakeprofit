package com.comprasco.bakeprofit.staging.resolver;

import java.util.Optional;
import com.comprasco.bakeprofit.staging.identity.SecondaryIdentityResolver;

import org.springframework.stereotype.Component;

import com.comprasco.bakeprofit.catalog.entity.Brand;
import com.comprasco.bakeprofit.catalog.entity.Product;
import com.comprasco.bakeprofit.catalog.repository.BrandRepository;
import com.comprasco.bakeprofit.catalog.repository.ProductRepository;
import com.comprasco.bakeprofit.catalog.service.BrandService;
import com.comprasco.bakeprofit.catalog.util.NetContentLabel;
import com.comprasco.bakeprofit.staging.entity.ScrapedOffer;
import com.comprasco.bakeprofit.staging.entity.StoreProductLink;
import com.comprasco.bakeprofit.staging.repository.StoreProductLinkRepository;
import com.comprasco.bakeprofit.store.rule.StoreDomainPolicy;

/**
 * Empareja una oferta ya filtrada con un producto del catálogo por su EAN normalizado,
 * o lo crea si el EAN es nuevo. Corre dentro de la transacción de la oferta.
 *
 * <p>
 * Un producto existente no se modifica: si la oferta trae otro tamaño, el EAN está mal
 * usado en alguna parte y unirlos mezclaría presentaciones distintas (RN-02). La marca
 * solo se resuelve al crear: buscarla o crearla para un producto que ya existe dejaría
 * marcas que nadie usa.
 * </p>
 *
 * <p>
 * Antes de crear, {@link SizeConflictCheck} confirma que las demás ofertas PENDING del mismo
 * EAN traigan el mismo tamaño: el tamaño del producto no depende de qué tienda llegó primero.
 * </p>
 */
@Component
public class OfferProductResolver {

    static final String DIFFERENT_SIZE_REASON =
            "El producto '%s' ya existe con otro tamaño (%s); la oferta trae %s";
    static final String UNKNOWN_BRAND_REASON =
            "Marca desconocida '%s': en este dominio solo se emparejan marcas existentes";
    static final String UNKNOWN_DEDUCED_BRAND_REASON =
            "Marca '%s' deducida del título y desconocida: un repuesto solo crea la marca que la tienda publica";
    static final String STORE_CODE_LINK_REASON =
            "Repuesto identificado por el código de la tienda (sin referencia del fabricante verificable)";
    private static final String NO_SIZE = "sin tamaño";

    private final ProductRepository productRepository;
    private final BrandRepository brandRepository;
    private final BrandService brandService;
    private final StoreDomainPolicy domainPolicy;
    private final SizeConflictCheck sizeConflictCheck;
    private final SecondaryIdentityResolver secondaryIdentity;
    private final StoreProductLinkRepository links;

    public OfferProductResolver(ProductRepository productRepository, BrandRepository brandRepository,
                                BrandService brandService, StoreDomainPolicy domainPolicy,
                                SizeConflictCheck sizeConflictCheck,
                                SecondaryIdentityResolver secondaryIdentity,
                                StoreProductLinkRepository links) {
        this.secondaryIdentity = secondaryIdentity;
        this.links = links;
        this.productRepository = productRepository;
        this.brandRepository = brandRepository;
        this.brandService = brandService;
        this.domainPolicy = domainPolicy;
        this.sizeConflictCheck = sizeConflictCheck;
    }

    /** Exactamente uno de los dos campos tiene valor. */
    public record Match(Product product, String rejection) {

        static Match of(Product product) {
            return new Match(product, null);
        }

        static Match rejected(String reason) {
            return new Match(null, reason);
        }

        public boolean isRejected() {
            return rejection != null;
        }
    }

    public Match resolve(ScrapedOffer offer, OfferScreening.Accepted accepted) {
        if (accepted.linkedProduct() != null) {
            return Match.of(accepted.linkedProduct());
        }
        if (accepted.reference() != null) {
            return resolveReference(offer, accepted.reference());
        }
        return productRepository.findByEan(accepted.gtin())
                .map(existing -> matchExisting(existing, offer, accepted))
                .orElseGet(() -> createProduct(offer, accepted));
    }

    public void rememberIdentity(ScrapedOffer offer, Product product) {
        secondaryIdentity.remember(offer, product);
    }

    private static Match matchExisting(Product existing, ScrapedOffer offer, OfferScreening.Accepted accepted) {
        if (existing.hasSize(accepted.netContent(), accepted.unitBase())) {
            return Match.of(existing);
        }
        return Match.rejected(DIFFERENT_SIZE_REASON.formatted(
                existing.getName(), sizeOf(existing),
                NetContentLabel.format(accepted.netContent(), accepted.unitBase())));
    }

    private Match createProduct(ScrapedOffer offer, OfferScreening.Accepted accepted) {
        Optional<String> sizeConflict = sizeConflictCheck.check(offer, accepted);
        if (sizeConflict.isPresent()) {
            return Match.rejected(sizeConflict.get());
        }
        String brandName = offer.getBrandName();
        if (!hasText(brandName)) {
            return Match.of(saveProduct(offer, accepted, null));
        }
        if (!domainPolicy.requiresExistingBrand(offer.getStore())) {
            return Match.of(saveProduct(offer, accepted, brandService.resolveByName(brandName)));
        }
        Optional<Brand> existingBrand = brandRepository.findByNameMatchingIndex(brandName.trim());
        return existingBrand
                .map(brand -> Match.of(saveProduct(offer, accepted, brand)))
                .orElseGet(() -> Match.rejected(UNKNOWN_BRAND_REASON.formatted(brandName.trim())));
    }

    /**
     * Repuesto (ADR-01). Global: se busca por marca + referencia normalizada y, si no existe, se crea.
     * Local: se busca por el código de la tienda y, si no existe, se crea con su enlace. La marca se
     * crea solo si la tienda la publica (y el dominio no exige marcas existentes); deducida del
     * título, debe existir. Sin marca conocida, la identidad global se rechaza; la local sigue sin marca.
     */
    private Match resolveReference(ScrapedOffer offer, ReferenceIdentity reference) {
        Brand brand = null;
        if (reference.hasBrand()) {
            boolean mayCreate = reference.brandPublished() && !domainPolicy.requiresExistingBrand(offer.getStore());
            brand = mayCreate
                    ? brandService.resolveByName(reference.brandName())
                    : brandRepository.findByNameMatchingIndex(reference.brandName()).orElse(null);
            if (brand == null && reference.global()) {
                String message = reference.brandPublished() ? UNKNOWN_BRAND_REASON : UNKNOWN_DEDUCED_BRAND_REASON;
                return Match.rejected(message.formatted(reference.brandName()));
            }
        }
        Brand productBrand = brand;
        if (reference.global()) {
            return Match.of(productRepository.findByBrandAndManufacturerRefNorm(productBrand, reference.reference())
                    .orElseGet(() -> productRepository.save(Product.withReference(offer.getName(),
                            offer.getScrapeTarget().getCategory(), productBrand, reference.manufacturerRef()))));
        }
        Long storeId = offer.getStore().getId();
        return Match.of(links.findByStoreIdAndStoreSku(storeId, reference.reference())
                .map(StoreProductLink::getProduct)
                .orElseGet(() -> {
                    Product product = productRepository.save(Product.withReference(offer.getName(),
                            offer.getScrapeTarget().getCategory(), productBrand, null));
                    links.save(StoreProductLink.storeCode(storeId, reference.reference(), product, STORE_CODE_LINK_REASON));
                    return product;
                }));
    }

    private Product saveProduct(ScrapedOffer offer, OfferScreening.Accepted accepted, Brand brand) {
        return productRepository.save(Product.withIdentity(
                offer.getName(), offer.getScrapeTarget().getCategory(), brand,
                accepted.gtin(), accepted.netContent(), accepted.unitBase()));
    }

    private static String sizeOf(Product product) {
        return product.hasNetContent()
                ? NetContentLabel.format(product.getNetContent(), product.getUnitBase())
                : NO_SIZE;
    }

    private static boolean hasText(String text) {
        return text != null && !text.isBlank();
    }
}
