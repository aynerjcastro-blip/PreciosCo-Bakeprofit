package com.comprasco.bakeprofit.follow.exception;

public class FollowLimitExceededException extends RuntimeException {
    public FollowLimitExceededException(int limit) {
        super("Tu plan Gratuito permite hasta %d seguimientos activos. Pasa a Premium para seguir más productos.".formatted(limit));
    }
}
