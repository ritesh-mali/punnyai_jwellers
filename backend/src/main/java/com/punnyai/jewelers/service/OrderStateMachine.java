package com.punnyai.jewelers.service;

import com.punnyai.jewelers.common.ApiException;
import com.punnyai.jewelers.entity.Order;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

public final class OrderStateMachine {
    private static final Map<Order.Status, Set<Order.Status>> ALLOWED = new EnumMap<>(Order.Status.class);

    static {
        ALLOWED.put(Order.Status.PENDING_PAYMENT, EnumSet.of(
                Order.Status.CONFIRMED, Order.Status.PAYMENT_FAILED, Order.Status.CANCELLED, Order.Status.FLAGGED_FOR_REFUND));
        ALLOWED.put(Order.Status.PAYMENT_FAILED, EnumSet.of(
                Order.Status.PENDING_PAYMENT, Order.Status.CANCELLED));
        ALLOWED.put(Order.Status.CONFIRMED, EnumSet.of(
                Order.Status.PROCESSING, Order.Status.PACKED, Order.Status.CANCELLED,
                Order.Status.REFUND_PENDING, Order.Status.FLAGGED_FOR_REFUND));
        ALLOWED.put(Order.Status.PROCESSING, EnumSet.of(
                Order.Status.PACKED, Order.Status.CANCELLED, Order.Status.REFUND_PENDING));
        ALLOWED.put(Order.Status.PACKED, EnumSet.of(
                Order.Status.SHIPPED, Order.Status.CANCELLED, Order.Status.REFUND_PENDING));
        ALLOWED.put(Order.Status.SHIPPED, EnumSet.of(
                Order.Status.IN_TRANSIT, Order.Status.OUT_FOR_DELIVERY, Order.Status.DELIVERED,
                Order.Status.RTO_INITIATED));
        ALLOWED.put(Order.Status.IN_TRANSIT, EnumSet.of(
                Order.Status.OUT_FOR_DELIVERY, Order.Status.DELIVERED, Order.Status.RTO_INITIATED));
        ALLOWED.put(Order.Status.OUT_FOR_DELIVERY, EnumSet.of(
                Order.Status.DELIVERED, Order.Status.RTO_INITIATED));
        ALLOWED.put(Order.Status.DELIVERED, EnumSet.of(
                Order.Status.RETURN_REQUESTED, Order.Status.PARTIALLY_REFUNDED, Order.Status.REFUND_PENDING));
        ALLOWED.put(Order.Status.RETURN_REQUESTED, EnumSet.of(
                Order.Status.RETURNED, Order.Status.DELIVERED));
        ALLOWED.put(Order.Status.RETURNED, EnumSet.of(
                Order.Status.REFUND_PENDING, Order.Status.REFUNDED, Order.Status.PARTIALLY_REFUNDED));
        ALLOWED.put(Order.Status.RTO_INITIATED, EnumSet.of(
                Order.Status.RTO_DELIVERED));
        ALLOWED.put(Order.Status.RTO_DELIVERED, EnumSet.of(
                Order.Status.REFUND_PENDING, Order.Status.REFUNDED, Order.Status.PARTIALLY_REFUNDED));
        ALLOWED.put(Order.Status.FLAGGED_FOR_REFUND, EnumSet.of(
                Order.Status.REFUND_PENDING, Order.Status.REFUNDED, Order.Status.PARTIALLY_REFUNDED, Order.Status.CANCELLED));
        ALLOWED.put(Order.Status.REFUND_PENDING, EnumSet.of(
                Order.Status.REFUNDED, Order.Status.PARTIALLY_REFUNDED));
        ALLOWED.put(Order.Status.PARTIALLY_REFUNDED, EnumSet.of(
                Order.Status.REFUNDED, Order.Status.REFUND_PENDING));
        ALLOWED.put(Order.Status.REFUNDED, EnumSet.noneOf(Order.Status.class));
        ALLOWED.put(Order.Status.CANCELLED, EnumSet.of(Order.Status.REFUND_PENDING, Order.Status.REFUNDED));
    }

    private OrderStateMachine() {}

    public static void assertCanTransition(Order.Status from, Order.Status to) {
        if (from == to) return;
        Set<Order.Status> allowed = ALLOWED.getOrDefault(from, Set.of());
        if (!allowed.contains(to)) {
            throw ApiException.conflict("Invalid order status transition from " + from + " to " + to + ".");
        }
    }
}
