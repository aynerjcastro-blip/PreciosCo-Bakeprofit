package com.comprasco.bakeprofit.ai.parts;

/**
 * Constantes de la sección de repuestos del asistente de IA.
 */
public final class PartsSection {

    /** Slug de la sección (el mismo que envía el frontend). */
    public static final String SLUG = "repuestos";

    /** Categoría raíz de la sección en la base de datos. */
    public static final String ROOT_NAME = "Repuestos automóviles";

    /**
     * Aviso de compatibilidad (DP-20). Lo agrega el backend al final de CADA respuesta: no
     * depende de que el modelo lo escriba. PreciosCo compara por referencia y no verifica
     * que una pieza sirva para un vehículo (DECISIONS, "Comparador de repuestos").
     */
    public static final String DISCLAIMER =
            "No verificamos la compatibilidad con tu vehículo. Antes de comprar, confirma la referencia "
                    + "con el manual, el fabricante o la tienda.";

    /** Respuesta cuando no se entiende qué pieza busca: se pregunta y no se cobra la consulta. */
    public static final String ASK_PART =
            "Cuéntame qué repuesto buscas y para qué carro: por ejemplo, \"pastillas de freno delanteras "
                    + "para Chevrolet Spark GT 2015\". Si tienes la referencia del fabricante, escríbela y la "
                    + "busco directamente.";

    private PartsSection() {
    }
}
