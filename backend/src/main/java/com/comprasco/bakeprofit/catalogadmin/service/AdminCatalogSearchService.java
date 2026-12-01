package com.comprasco.bakeprofit.catalogadmin.service;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PagedModel;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.comprasco.bakeprofit.catalog.entity.Category;
import com.comprasco.bakeprofit.catalog.entity.Product;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminCategoryResponse;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminCategorySearchCriteria;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminProductResponse;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminProductSearchCriteria;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminStoreResponse;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminStoreSearchCriteria;
import com.comprasco.bakeprofit.catalogadmin.dto.RelationCount;
import com.comprasco.bakeprofit.catalogadmin.repository.AdminCatalogSearchRepository;
import com.comprasco.bakeprofit.catalogadmin.repository.AdminCatalogSpecifications;
import com.comprasco.bakeprofit.catalogadmin.repository.CatalogRelationsRepository;
import com.comprasco.bakeprofit.price.dto.ProductImage;
import com.comprasco.bakeprofit.price.repository.PriceRepository;
import com.comprasco.bakeprofit.store.entity.Store;

/**
 * Listados del panel de categorías, tiendas y productos (HT-26, D7): paginados (20 por página,
 * máximo 50), de la más reciente a la más antigua, con los inactivos incluidos y los conteos de
 * relaciones de cada fila, calculados en una sola consulta por página. Las filas no traen avisos ni
 * lo que arrastra una cascada: eso solo lo trae el detalle (D6). Las marcas se listan en
 * {@link AdminBrandService}.
 */
@Service
@Transactional(readOnly = true)
public class AdminCatalogSearchService {

    public static final int MAX_PAGE_SIZE = AdminBrandService.MAX_PAGE_SIZE;

    // El id desempata para que las páginas no repitan ni salten filas con la misma fecha
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("registrationDate"), Sort.Order.desc("id"));

    private final AdminCatalogSearchRepository search;
    private final CatalogRelationsRepository relations;
    private final PriceRepository prices;

    public AdminCatalogSearchService(AdminCatalogSearchRepository search, CatalogRelationsRepository relations,
            PriceRepository prices) {
        this.search = search;
        this.relations = relations;
        this.prices = prices;
    }

    public PagedModel<AdminCategoryResponse> categories(AdminCategorySearchCriteria criteria, int page, int size) {
        Page<Category> found = search.categories(AdminCatalogSpecifications.matching(criteria), pageable(page, size));
        Map<Long, List<RelationCount>> counts = relations.relationsOfCategories(ids(found, Category::getId));
        return new PagedModel<>(found.map(category -> AdminCategoryResponse.from(
                category, counts.getOrDefault(category.getId(), List.of()), List.of(), null, List.of())));
    }

    public PagedModel<AdminStoreResponse> stores(AdminStoreSearchCriteria criteria, int page, int size) {
        Page<Store> found = search.stores(AdminCatalogSpecifications.matching(criteria), pageable(page, size));
        Map<Long, List<RelationCount>> counts = relations.relationsOfStores(ids(found, Store::getId));
        return new PagedModel<>(found.map(store -> AdminStoreResponse.from(
                store, counts.getOrDefault(store.getId(), List.of()), List.of())));
    }

    public PagedModel<AdminProductResponse> products(AdminProductSearchCriteria criteria, int page, int size) {
        Page<Product> found = search.products(AdminCatalogSpecifications.matching(criteria), pageable(page, size));
        Collection<Long> productIds = ids(found, Product::getId);
        Map<Long, List<RelationCount>> counts = relations.relationsOfProducts(productIds);
        Map<Long, String> images = imagesOf(productIds);
        return new PagedModel<>(found.map(product -> AdminProductResponse.from(
                product, counts.getOrDefault(product.getId(), List.of())).withImageUrl(images.get(product.getId()))));
    }

    /**
     * Foto de cada producto de la página en una sola consulta: la del precio vigente más barato que
     * tenga foto (la consulta viene ordenada por precio, así que gana la primera).
     */
    private Map<Long, String> imagesOf(Collection<Long> productIds) {
        if (productIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, String> images = new java.util.HashMap<>();
        for (ProductImage image : prices.findCurrentImagesByProductIds(productIds)) {
            images.putIfAbsent(image.productId(), image.imageUrl());
        }
        return images;
    }

    /** La página mínima es 0 y un tamaño fuera de rango se ajusta entre 1 y {@link #MAX_PAGE_SIZE}. */
    private static Pageable pageable(int page, int size) {
        return PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                NEWEST_FIRST);
    }

    private static <T> Collection<Long> ids(Page<T> found, Function<T, Long> id) {
        return found.getContent().stream().map(id).toList();
    }
}