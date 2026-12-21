package com.punnyai.jewelers.repository;
import com.punnyai.jewelers.entity.Refund;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface RefundRepository extends JpaRepository<Refund, Long> {
    List<Refund> findByOrderIdOrderByCreatedAtDesc(Long orderId);
    List<Refund> findAllByOrderByCreatedAtDesc();
}
