package com.punnyai.jewelers.repository;
import com.punnyai.jewelers.entity.Order;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
public interface OrderRepository extends JpaRepository<Order, Long> {
    Optional<Order> findByOrderNumber(String orderNumber);
    List<Order> findByUserIdOrderByCreatedAtDesc(Long userId);
    List<Order> findByUserIdAndOrderTypeOrderByCreatedAtDesc(Long userId, Order.OrderType orderType);
    List<Order> findAllByOrderByCreatedAtDesc();
    List<Order> findByStatus(Order.Status status);
    long countByStatus(Order.Status status);
    List<Order> findByIsDemoTrue();
}
