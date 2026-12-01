package com.comprasco.bakeprofit.catalogadmin.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.support.SimpleJpaRepository;
import org.springframework.stereotype.Repository;

import com.comprasco.bakeprofit.catalog.entity.Category;
import com.comprasco.bakeprofit.catalog.entity.Product;
import com.comprasco.bakeprofit.store.entity.Store;

import jakarta.persistence.EntityManager;

/**
 * Consultas con filtros de los listados del panel (HT-26, D7). Envuelve {@link SimpleJpaRepository}
 * para consultar con especificaciones sin modificar los repositorios de categorías y tiendas, que no
 * las soportan y son de otros módulos. Se usa dentro de la transacción del servicio.
 */
@Repository
public class AdminCatalogSearchRepository {

    private final SimpleJpaRepository<Category, Long> categories;
    private final SimpleJpaRepository<Store, Long> stores;
    private final SimpleJpaRepository<Product, Long> products;

    public AdminCatalogSearchRepository(EntityManager entityManager) {
        this.categories = new SimpleJpaRepository<>(Category.class, entityManager);
        this.stores = new SimpleJpaRepository<>(Store.class, entityManager);
        this.products = new SimpleJpaRepository<>(Product.class, entityManager);
    }

    public Page<Category> categories(Specification<Category> filters, Pageable pageable) {
        return categories.findAll(filters, pageable);
    }

    public Page<Store> stores(Specification<Store> filters, Pageable pageable) {
        return stores.findAll(filters, pageable);
    }

    public Page<Product> products(Specification<Product> filters, Pageable pageable) {
        return products.findAll(filters, pageable);
    }
}