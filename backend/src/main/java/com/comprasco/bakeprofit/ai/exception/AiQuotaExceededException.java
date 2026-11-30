package com.comprasco.bakeprofit.ai.exception;

/**
 * Se lanza cuando el usuario FREE agotó su cuota mensual de consultas IA.
 */
public class AiQuotaExceededException extends RuntimeException {

    private final AiQuotaType quotaType;

    public AiQuotaExceededException(int used, int limit) {
        super("Has alcanzado el límite de %d consultas de IA este mes (usadas: %d). Puedes pasar a Premium para continuar."
                .formatted(limit, used));
        this.quotaType = AiQuotaType.CONSULTA;
    }

    protected AiQuotaExceededException(String message, AiQuotaType quotaType) {
        super(message);
        this.quotaType = quotaType;
    }

    public AiQuotaType getQuotaType() {
        return quotaType;
    }
}
