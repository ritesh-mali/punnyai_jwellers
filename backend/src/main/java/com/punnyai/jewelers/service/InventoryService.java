package com.punnyai.jewelers.service;

import com.punnyai.jewelers.common.ApiException;
import com.punnyai.jewelers.entity.*;
import com.punnyai.jewelers.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class InventoryService {
    private final InventoryItemRepository inventoryItemRepository;
    private final InventoryMovementRepository movementRepository;
    private final StockReservationRepository reservationRepository;
    private final OrderRepository orderRepository;
    private final OrderStatusHistoryRepository statusHistoryRepository;

    @Transactional
    public InventoryItem getOrLock(Product product, ProductVariant variant) {
        if (variant != null) {
            return inventoryItemRepository.findVariantForUpdate(product.getId(), variant.getId())
                    .orElseThrow(() -> ApiException.conflict("Inventory record missing for variant " + variant.getVariantSku()));
        }
        return inventoryItemRepository.findBaseForUpdate(product.getId())
                .orElseThrow(() -> ApiException.conflict("Inventory record missing for product " + product.getSku()));
    }

    @Transactional
    public StockReservation reserveForOrder(Order order, Product product, ProductVariant variant, int qty, Instant expiresAt, User actor) {
        InventoryItem item = getOrLock(product, variant);
        int available = item.getAvailableQty();
        if (available < qty) {
            throw ApiException.conflict("Insufficient stock for " + product.getName() + ". Available: " + available + ", requested: " + qty + ".");
        }
        item.setReservedQty(item.getReservedQty() + qty);
        inventoryItemRepository.save(item);

        recordMovement(item, InventoryMovement.Bucket.RESERVED, InventoryMovement.MovementType.RESERVE, qty,
                "ORDER", order.getOrderNumber(), "Stock reserved for order " + order.getOrderNumber(), actor);

        return reservationRepository.save(StockReservation.builder()
                .order(order)
                .inventoryItem(item)
                .quantity(qty)
                .status(StockReservation.Status.ACTIVE)
                .expiresAt(expiresAt)
                .build());
    }

    /**
     * Attempts to consume reservations for a confirmed order.
     * If a reservation expired before payment arrived, rechecks live finished stock under pessimistic lock.
     * Returns true if stock was secured & consumed, or false if unavailable (caller should flag order for refund!).
     */
    @Transactional
    public boolean consumeReservationsOrRecheck(Order order, User actor) {
        List<StockReservation> reservations = reservationRepository.findByOrderId(order.getId());
        if (reservations.isEmpty()) return true;

        boolean hasExpired = reservations.stream().anyMatch(r -> r.getStatus() == StockReservation.Status.EXPIRED || r.getStatus() == StockReservation.Status.RELEASED);
        if (!hasExpired) {
            for (StockReservation r : reservations) {
                if (r.getStatus() != StockReservation.Status.ACTIVE) continue;
                InventoryItem item = inventoryItemRepository.findByIdForUpdate(r.getInventoryItem().getId()).orElseThrow();
                item.setReservedQty(Math.max(0, item.getReservedQty() - r.getQuantity()));
                item.setFinishedQty(Math.max(0, item.getFinishedQty() - r.getQuantity()));
                inventoryItemRepository.save(item);
                r.setStatus(StockReservation.Status.CONSUMED);
                reservationRepository.save(r);
                recordMovement(item, InventoryMovement.Bucket.FINISHED, InventoryMovement.MovementType.SALE, -r.getQuantity(),
                        "ORDER", order.getOrderNumber(), "Consumed reservation on payment confirmation", actor);
            }
            return true;
        }

        // Late payment path: recheck all items before decrementing anything
        for (StockReservation r : reservations) {
            InventoryItem item = inventoryItemRepository.findByIdForUpdate(r.getInventoryItem().getId()).orElseThrow();
            if (item.getAvailableQty() < r.getQuantity()) {
                return false;
            }
        }
        for (StockReservation r : reservations) {
            InventoryItem item = inventoryItemRepository.findByIdForUpdate(r.getInventoryItem().getId()).orElseThrow();
            item.setFinishedQty(Math.max(0, item.getFinishedQty() - r.getQuantity()));
            inventoryItemRepository.save(item);
            r.setStatus(StockReservation.Status.CONSUMED);
            reservationRepository.save(r);
            recordMovement(item, InventoryMovement.Bucket.FINISHED, InventoryMovement.MovementType.SALE, -r.getQuantity(),
                    "ORDER", order.getOrderNumber(), "Rechecked & consumed after reservation expiry", actor);
        }
        return true;
    }

    @Transactional
    public void releaseReservations(Order order, StockReservation.Status targetStatus, String note, User actor) {
        List<StockReservation> reservations = reservationRepository.findByOrderId(order.getId());
        for (StockReservation r : reservations) {
            if (r.getStatus() != StockReservation.Status.ACTIVE) continue;
            InventoryItem item = inventoryItemRepository.findByIdForUpdate(r.getInventoryItem().getId()).orElseThrow();
            item.setReservedQty(Math.max(0, item.getReservedQty() - r.getQuantity()));
            inventoryItemRepository.save(item);
            r.setStatus(targetStatus);
            reservationRepository.save(r);
            recordMovement(item, InventoryMovement.Bucket.RESERVED, InventoryMovement.MovementType.RELEASE, -r.getQuantity(),
                    "ORDER", order.getOrderNumber(), note, actor);
        }
    }

    @Transactional
    public void restockCancelledPaidOrder(Order order, User actor) {
        for (OrderItem oi : order.getItems()) {
            InventoryItem item = oi.getVariant() != null
                    ? inventoryItemRepository.findVariantForUpdate(oi.getProduct().getId(), oi.getVariant().getId()).orElse(null)
                    : inventoryItemRepository.findBaseForUpdate(oi.getProduct().getId()).orElse(null);
            if (item == null) continue;
            item.setFinishedQty(item.getFinishedQty() + oi.getQuantity());
            inventoryItemRepository.save(item);
            recordMovement(item, InventoryMovement.Bucket.FINISHED, InventoryMovement.MovementType.RETURN, oi.getQuantity(),
                    "ORDER", order.getOrderNumber(), "Restocked from cancelled/returned order", actor);
        }
    }

    @Transactional
    public InventoryItem adjustBucket(Long inventoryItemId, InventoryMovement.Bucket bucket, int delta,
                                      InventoryMovement.MovementType type, String notes, User actor) {
        InventoryItem item = inventoryItemRepository.findByIdForUpdate(inventoryItemId)
                .orElseThrow(() -> ApiException.notFound("Inventory item not found."));
        switch (bucket) {
            case RAW -> item.setRawQty(Math.max(0, item.getRawQty() + delta));
            case WIP -> item.setWipQty(Math.max(0, item.getWipQty() + delta));
            case FINISHED -> {
                int next = item.getFinishedQty() + delta;
                if (next < item.getReservedQty()) {
                    throw ApiException.conflict("Cannot reduce finished stock below reserved quantity (" + item.getReservedQty() + ").");
                }
                item.setFinishedQty(next);
            }
            case DAMAGED -> item.setDamagedQty(Math.max(0, item.getDamagedQty() + delta));
            case RESERVED -> throw ApiException.badRequest("Reserved stock is managed automatically by orders.");
        }
        inventoryItemRepository.save(item);
        recordMovement(item, bucket, type, delta, "MANUAL", String.valueOf(item.getId()), notes, actor);
        return item;
    }

    @Scheduled(fixedDelay = 60_000)
    @Transactional
    public void expireStaleReservations() {
        List<StockReservation> expired = reservationRepository.findByStatusAndExpiresAtBefore(
                StockReservation.Status.ACTIVE, Instant.now());
        for (StockReservation r : expired) {
            Order order = r.getOrder();
            if (order.getStatus() == Order.Status.PENDING_PAYMENT) {
                InventoryItem item = inventoryItemRepository.findByIdForUpdate(r.getInventoryItem().getId()).orElse(null);
                if (item != null) {
                    item.setReservedQty(Math.max(0, item.getReservedQty() - r.getQuantity()));
                    inventoryItemRepository.save(item);
                    recordMovement(item, InventoryMovement.Bucket.RESERVED, InventoryMovement.MovementType.RELEASE, -r.getQuantity(),
                            "RESERVATION_EXPIRED", order.getOrderNumber(), "Reservation expired automatically", null);
                }
                r.setStatus(StockReservation.Status.EXPIRED);
                reservationRepository.save(r);
                log.info("Expired reservation {} for order {}", r.getId(), order.getOrderNumber());
            }
        }
    }

    private void recordMovement(InventoryItem item, InventoryMovement.Bucket bucket, InventoryMovement.MovementType type,
                                int delta, String refType, String refId, String notes, User actor) {
        movementRepository.save(InventoryMovement.builder()
                .inventoryItem(item)
                .bucket(bucket)
                .movementType(type)
                .quantityDelta(delta)
                .referenceType(refType)
                .referenceId(refId)
                .notes(notes)
                .createdBy(actor)
                .build());
    }
}
