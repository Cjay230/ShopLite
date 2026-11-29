package com.shoplite.entity;

import com.shoplite.exception.BusinessRuleException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OrderTest {
    private Order newOrder() {
        return new Order(new Customer("Test Customer", "test@test.com"));
    }

    @Test
    void newOrder_isPlaced() {
        assertThat(newOrder().getStatus()).isEqualTo(OrderStatus.PLACED);
    }

    @Test
    void cancel_twice_throws() {
        Order order = newOrder();
        order.cancel();

        assertThatThrownBy(order::cancel)
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("CANCELLED");
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
    }

    @Test
    void ship_afterCancel_throws() {
        Order order = newOrder();
        order.cancel();

        assertThatThrownBy(order::ship).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void cancel_afterShip_throws() {
        Order order = newOrder();
        order.ship();

        assertThatThrownBy(order::cancel).isInstanceOf(BusinessRuleException.class);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.SHIPPED);
    }

    @Test
    void canTransitionTo_onlyFromPlaced() {
        assertThat(OrderStatus.PLACED.canTransitionTo(OrderStatus.SHIPPED)).isTrue();
        assertThat(OrderStatus.PLACED.canTransitionTo(OrderStatus.CANCELLED)).isTrue();
        assertThat(OrderStatus.PLACED.canTransitionTo(OrderStatus.PLACED)).isFalse();
        for (OrderStatus next : OrderStatus.values()) {
            assertThat(OrderStatus.SHIPPED.canTransitionTo(next)).isFalse();
            assertThat(OrderStatus.CANCELLED.canTransitionTo(next)).isFalse();
        }
    }

    @Test
    void calculateTotal_sumsLinesExactly() {
        Category category = new Category("Test");
        Product mouse = new Product("Mouse", null, new BigDecimal("19.99"), 10, category);
        Product cable = new Product("Cable", null, new BigDecimal("0.10"), 10, category);
        Order order = newOrder();
        order.addItem(new OrderItem(order, mouse, 3, mouse.getPrice()));
        order.addItem(new OrderItem(order, cable, 3, cable.getPrice()));

        order.calculateTotal();

        assertThat(order.getTotal().compareTo(new BigDecimal("60.27"))).isZero();
    }
}
