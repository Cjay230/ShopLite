package com.shoplite.entity;

/**
 * The order workflow. The allowed transitions live here and nowhere else:
 * PLACED -> SHIPPED, PLACED -> CANCELLED. SHIPPED and CANCELLED are final.
 */
public enum OrderStatus {
    PLACED,
    SHIPPED,
    CANCELLED;

    public boolean canTransitionTo(OrderStatus next) {
        return this == PLACED && (next == SHIPPED || next == CANCELLED);
    }
}
