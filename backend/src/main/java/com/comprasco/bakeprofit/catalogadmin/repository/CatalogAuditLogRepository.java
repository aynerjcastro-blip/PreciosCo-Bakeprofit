package com.comprasco.bakeprofit.catalogadmin.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.comprasco.bakeprofit.catalogadmin.entity.CatalogAuditLog;
import com.comprasco.bakeprofit.catalogadmin.entity.CatalogEntityType;

public interface CatalogAuditLogRepository extends JpaRepository<CatalogAuditLog, Long> {

    Page<CatalogAuditLog> findByEntityTypeAndEntityId(CatalogEntityType entityType, Long entityId, Pageable pageable);
}