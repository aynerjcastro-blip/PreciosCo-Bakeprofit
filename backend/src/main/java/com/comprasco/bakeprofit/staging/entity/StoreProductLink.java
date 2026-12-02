package com.comprasco.bakeprofit.staging.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity 
@Getter 
@NoArgsConstructor 
@Table(name = "store_product_links")
public class StoreProductLink {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) 
    private Long id;

    private Long storeId;

    @Column(length = 100) 
    private String storeSku;

    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "product_id")
    private com.comprasco.bakeprofit.catalog.entity.Product product;
    
    @Column(columnDefinition = "text") 
    private String reason;

    /** Código propio de una tienda que identifica uno de sus productos (repuestos sin referencia del fabricante). */
    public static StoreProductLink storeCode(Long storeId, String storeSku,
            com.comprasco.bakeprofit.catalog.entity.Product product, String reason) {
        StoreProductLink link = new StoreProductLink();
        link.storeId = java.util.Objects.requireNonNull(storeId);
        link.storeSku = java.util.Objects.requireNonNull(storeSku);
        link.product = java.util.Objects.requireNonNull(product);
        link.reason = java.util.Objects.requireNonNull(reason);
        return link;
    }
}
