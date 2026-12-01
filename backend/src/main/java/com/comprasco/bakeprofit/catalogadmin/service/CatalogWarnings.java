package com.comprasco.bakeprofit.catalogadmin.service;

import com.comprasco.bakeprofit.catalogadmin.dto.RelationCount;

/**
 * Textos de los avisos que el panel muestra antes de confirmar (HT-26, D6). Advierten, no bloquean:
 * quien decide es el administrador.
 */
final class CatalogWarnings {

    private CatalogWarnings() {
    }

    /** Renombrar una marca cambia el nombre contra el que el procesador compara la de cada oferta. */
    static String brandRename(long products) {
        return ("Los scrapers comparan la marca de cada oferta por su nombre. Esta marca tiene %s; si la renombras, "
                + "una oferta que llegue con el nombre anterior dejará de coincidir.")
                .formatted(new RelationCount("producto", "productos", products).describe());
    }

    /** Los scrapers y los scripts de HT-08 buscan la tienda por nombre (lower(s.name)). */
    static String storeRename(long scrapeTargets) {
        return ("Los scrapers y los scripts de HT-08 buscan la tienda por nombre. Esta tienda tiene %s; si la "
                + "renombras, dejarán de encontrarla y su captura se apagará sin avisar.")
                .formatted(new RelationCount(RelationCount.SCRAPE_TARGET, RelationCount.SCRAPE_TARGETS,
                        scrapeTargets).describe());
    }

    /** StoreDomainPolicy decide las reglas del procesador por el nombre de la sección raíz. */
    static String processorDomainRename(String sectionName) {
        return ("«%s» es un dominio con reglas propias del procesador de scrapers (marcas existentes o identidad "
                + "pendiente). Si la renombras, esas reglas se apagan en silencio.")
                .formatted(sectionName);
    }

    /** Activar o desactivar una raíz actualiza en bloque; al reactivar, también revive lo apagado a mano. */
    static String rootCascade() {
        return "Al activar o desactivar una sección se actualizan en bloque sus categorías, tiendas y productos. "
                + "Al reactivarla también se reactivan los que alguien hubiera desactivado a mano.";
    }
}