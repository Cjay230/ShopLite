package com.shoplite.entity;

public enum OrderStatus {
    PLACED,
    SHIPPED,
    CANCELLED;

    public boolean canTransitionTo(OrderStatus next) {
        return this == PLACED && (next == SHIPPED || next == CANCELLED);
    }
}
