package com.comprasco.bakeprofit.staging.resolver;

import static com.comprasco.bakeprofit.staging.StagingFixtures.SPARE_PARTS;
import static com.comprasco.bakeprofit.staging.StagingFixtures.offer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.comprasco.bakeprofit.catalog.entity.Brand;
import com.comprasco.bakeprofit.catalog.entity.Product;
import com.comprasco.bakeprofit.catalog.repository.BrandRepository;
import com.comprasco.bakeprofit.catalog.repository.ProductRepository;
import com.comprasco.bakeprofit.catalog.service.BrandService;
import com.comprasco.bakeprofit.staging.config.StagingProperties;
import com.comprasco.bakeprofit.staging.entity.ScrapedOffer;
import com.comprasco.bakeprofit.staging.entity.StoreProductLink;
import com.comprasco.bakeprofit.staging.identity.SecondaryIdentityResolver;
import com.comprasco.bakeprofit.staging.repository.EanSizeOverrideRepository;
import com.comprasco.bakeprofit.staging.repository.StoreProductLinkRepository;
import com.comprasco.bakeprofit.store.rule.StoreDomainPolicy;

/** Repuestos (ADR-01): identidad por marca + referencia del fabricante, o por el código de la tienda. */
class ReferenceIdentityTest {

    private static final String PART_NAME = "Pastillas de freno delanteras Bosch Spark GT";

    private final ProductRepository products = mock(ProductRepository.class);
    private final BrandRepository brands = mock(BrandRepository.class);
    private final BrandService brandService = mock(BrandService.class);
    private final StoreProductLinkRepository links = mock(StoreProductLinkRepository.class);

    private StoreDomainPolicy policy;
    private OfferScreening screening;
    private OfferProductResolver resolver;
    private Brand bosch;

    @BeforeEach
    void setUp() {
        // Como en producción tras este cambio: sin identidad pendiente y sin exigir marcas existentes
        policy = new StoreDomainPolicy(new StagingProperties(false, 2, Duration.ofDays(2), Duration.ofDays(7),
                List.of(), List.of(), List.of(SPARE_PARTS)));
        screening = new OfferScreening(policy, mock(EanSizeOverrideRepository.class), links,
                mock(SecondaryIdentityResolver.class));
        resolver = new OfferProductResolver(products, brands, brandService, policy,
                mock(SizeConflictCheck.class), mock(SecondaryIdentityResolver.class), links);
        bosch = mock(Brand.class);
        when(products.save(any(Product.class))).thenAnswer(call -> call.getArgument(0));
    }

    private static ScrapedOffer part(String sku, String brand, String reason) {
        ScrapedOffer offer = offer(SPARE_PARTS);
        when(offer.getEan()).thenReturn(null);
        when(offer.getNetContent()).thenReturn(null);
        when(offer.getUnitBase()).thenReturn(null);
        when(offer.getName()).thenReturn(PART_NAME);
        when(offer.getStoreSku()).thenReturn(sku);
        when(offer.getBrandName()).thenReturn(brand);
        when(offer.getReason()).thenReturn(reason);
        return offer;
    }

    private OfferProductResolver.Match process(ScrapedOffer offer) {
        OfferScreening.Result screened = screening.screen(offer);
        assertThat(screened.isRejected()).as(screened.rejection()).isFalse();
        return resolver.resolve(offer, screened.accepted());
    }

    // ── Lectura del contrato del scraper ──

    @Test
    void manufacturerReferenceWithBrandIsAGlobalIdentity() {
        ReferenceIdentity identity = ReferenceIdentity.of(part("0986494525", "BOSCH",
                "ref_raw=0 986 494 525|src=OEM_OR_MFG|brand_src=PUBLISHED"));

        assertThat(identity.global()).isTrue();
        assertThat(identity.reference()).isEqualTo("0986494525");
        assertThat(identity.manufacturerRef()).isEqualTo("0 986 494 525");
        assertThat(identity.brandPublished()).isTrue();
    }

    @Test
    void storeCodesAndReferencesWithoutBrandAreLocal() {
        assertThat(ReferenceIdentity.of(part("IMP4471", "BOSCH",
                "ref_raw=IMP-4471|src=STORE_INTERNAL|brand_src=PUBLISHED")).global()).isFalse();
        assertThat(ReferenceIdentity.of(part("0986494525", null,
                "ref_raw=0986494525|src=OEM_OR_MFG|brand_src=NONE|notas=MARCA_AUSENTE")).global()).isFalse();
    }

    @Test
    void anUnreadableReasonFallsBackToTheLocalIdentity() {
        // Una oferta reencolada a mano ya no tiene el contrato: nunca se une con otra tienda
        ReferenceIdentity identity = ReferenceIdentity.of(part("0986494525", "BOSCH", "La oferta no trae EAN"));

        assertThat(identity.global()).isFalse();
        assertThat(identity.manufacturerRef()).isNull();
    }

    @Test
    void aRawReferenceThatDoesNotNormalizeToTheSkuIsNotStored() {
        ReferenceIdentity identity = ReferenceIdentity.of(part("0986494525", "BOSCH",
                "ref_raw=OTRA-COSA|src=OEM_OR_MFG|brand_src=PUBLISHED"));

        assertThat(identity.manufacturerRef()).isEqualTo("0986494525");
    }

    // ── Filtro ──

    @Test
    void sparePartsDoNotNeedEanNorNetContent() {
        OfferScreening.Result result = screening.screen(part("0986494525", "BOSCH",
                "ref_raw=0986494525|src=OEM_OR_MFG|brand_src=PUBLISHED"));

        assertThat(result.isRejected()).isFalse();
        assertThat(result.accepted().gtin()).isNull();
        assertThat(result.accepted().reference()).isNotNull();
    }

    @Test
    void withoutReferenceNorStoreCodeThereIsNoIdentity() {
        assertThat(screening.screen(part(null, "BOSCH", "ref_raw=|src=NONE|brand_src=PUBLISHED")).rejection())
                .isEqualTo(OfferScreening.NO_REFERENCE_REASON);
        assertThat(screening.screen(part("--", "BOSCH", "ref_raw=--|src=NONE|brand_src=PUBLISHED")).rejection())
                .isEqualTo(OfferScreening.NO_REFERENCE_REASON);
    }

    @Test
    void pendingIdentityStillWinsWhileTheDomainIsListedThere() {
        // StagingFixtures tiene Repuestos en identity-pending-domains: la guarda anterior sigue mandando
        OfferScreening guarded = new OfferScreening(com.comprasco.bakeprofit.staging.StagingFixtures.domainPolicy(),
                mock(EanSizeOverrideRepository.class), links, mock(SecondaryIdentityResolver.class));

        assertThat(guarded.screen(part("0986494525", "BOSCH", "src=OEM_OR_MFG|brand_src=PUBLISHED")).rejection())
                .isEqualTo(OfferScreening.PENDING_IDENTITY_REASON);
    }

    // ── Producto ──

    @Test
    void globalIdentityReusesTheProductOfAnotherStore() {
        Product existing = new Product();
        existing.setId(40L);
        when(brandService.resolveByName("BOSCH")).thenReturn(bosch);
        when(products.findByBrandAndManufacturerRefNorm(bosch, "0986494525")).thenReturn(Optional.of(existing));

        OfferProductResolver.Match match = process(part("0986494525", "BOSCH",
                "ref_raw=0 986 494 525|src=OEM_OR_MFG|brand_src=PUBLISHED"));

        assertThat(match.product()).isSameAs(existing);
        verify(products, never()).save(any());
        verifyNoInteractions(links);
    }

    @Test
    void globalIdentityCreatesTheProductWithBrandAndReference() {
        when(brandService.resolveByName("BOSCH")).thenReturn(bosch);
        when(products.findByBrandAndManufacturerRefNorm(bosch, "0986494525")).thenReturn(Optional.empty());

        Product created = process(part("0986494525", "BOSCH",
                "ref_raw=0 986 494 525|src=OEM_OR_MFG|brand_src=PUBLISHED")).product();

        assertThat(created.getBrand()).isSameAs(bosch);
        assertThat(created.getManufacturerRef()).isEqualTo("0 986 494 525");
        assertThat(created.getEan()).isNull();
        assertThat(created.hasNetContent()).isFalse();
        assertThat(created.getName()).isEqualTo(PART_NAME);
    }

    @Test
    void aBrandDeducedFromTheTitleMustAlreadyExist() {
        when(brands.findByNameMatchingIndex("KYB")).thenReturn(Optional.empty());

        OfferProductResolver.Match match = process(part("341300", "KYB",
                "ref_raw=341300|src=OEM_OR_MFG|brand_src=TITLE_HEURISTIC"));

        assertThat(match.rejection()).isEqualTo(OfferProductResolver.UNKNOWN_DEDUCED_BRAND_REASON.formatted("KYB"));
        verify(brandService, never()).resolveByName(any());
        verify(products, never()).save(any());
    }

    @Test
    void aBrandDeducedFromTheTitleIsUsedWhenItExists() {
        Brand kyb = mock(Brand.class);
        when(brands.findByNameMatchingIndex("KYB")).thenReturn(Optional.of(kyb));
        when(products.findByBrandAndManufacturerRefNorm(kyb, "341300")).thenReturn(Optional.empty());

        Product created = process(part("341300", "KYB",
                "ref_raw=341300|src=OEM_OR_MFG|brand_src=TITLE_HEURISTIC")).product();

        assertThat(created.getBrand()).isSameAs(kyb);
        verify(brandService, never()).resolveByName(any());
    }

    @Test
    void storeCodeCreatesASingleStoreProductAndRemembersTheCode() {
        when(brandService.resolveByName("BOSCH")).thenReturn(bosch);
        when(links.findByStoreIdAndStoreSku(1L, "IMP4471")).thenReturn(Optional.empty());

        Product created = process(part("IMP4471", "BOSCH",
                "ref_raw=IMP-4471|src=STORE_INTERNAL|brand_src=PUBLISHED")).product();

        assertThat(created.getManufacturerRef()).isNull();
        assertThat(created.getBrand()).isSameAs(bosch);
        verify(links).save(any(StoreProductLink.class));
        verify(products, never()).findByBrandAndManufacturerRefNorm(any(), any());
    }

    @Test
    void storeCodeReusesItsProductOnTheNextRun() {
        Product existing = new Product();
        StoreProductLink link = StoreProductLink.storeCode(1L, "IMP4471", existing, "x");
        when(brandService.resolveByName("BOSCH")).thenReturn(bosch);
        when(links.findByStoreIdAndStoreSku(1L, "IMP4471")).thenReturn(Optional.of(link));

        assertThat(process(part("IMP4471", "BOSCH",
                "ref_raw=IMP-4471|src=STORE_INTERNAL|brand_src=PUBLISHED")).product()).isSameAs(existing);
        verify(products, never()).save(any());
        verify(links, never()).save(any());
    }

    @Test
    void anUnknownDeducedBrandDoesNotBlockALocalProduct() {
        when(brands.findByNameMatchingIndex("XYZ")).thenReturn(Optional.empty());
        when(links.findByStoreIdAndStoreSku(1L, "ZR998")).thenReturn(Optional.empty());

        Product created = process(part("ZR998", "XYZ",
                "ref_raw=ZR998|src=STORE_INTERNAL|brand_src=TITLE_HEURISTIC")).product();

        assertThat(created.getBrand()).isNull();
    }

    @Test
    void existingBrandsOnlyDomainNeverCreatesBrands() {
        StoreDomainPolicy strict = new StoreDomainPolicy(new StagingProperties(false, 2, Duration.ofDays(2),
                Duration.ofDays(7), List.of(SPARE_PARTS), List.of(), List.of(SPARE_PARTS)));
        OfferProductResolver strictResolver = new OfferProductResolver(products, brands, brandService, strict,
                mock(SizeConflictCheck.class), mock(SecondaryIdentityResolver.class), links);
        ScrapedOffer offer = part("0986494525", "BOSCH", "ref_raw=0986494525|src=OEM_OR_MFG|brand_src=PUBLISHED");
        when(brands.findByNameMatchingIndex("BOSCH")).thenReturn(Optional.empty());

        OfferProductResolver.Match match = strictResolver.resolve(offer, screening.screen(offer).accepted());

        assertThat(match.rejection()).isEqualTo(OfferProductResolver.UNKNOWN_BRAND_REASON.formatted("BOSCH"));
        verify(brandService, never()).resolveByName(any());
    }
}
