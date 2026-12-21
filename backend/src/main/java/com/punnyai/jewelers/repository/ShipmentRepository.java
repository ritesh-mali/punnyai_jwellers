package com.punnyai.jewelers.repository;
import com.punnyai.jewelers.entity.Shipment;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
public interface ShipmentRepository extends JpaRepository<Shipment, Long> {
    List<Shipment> findByOrderIdOrderByCreatedAtDesc(Long orderId);
    Optional<Shipment> findByAwbCode(String awbCode);
    Optional<Shipment> findFirstByOrderIdOrderByCreatedAtDesc(Long orderId);
    List<Shipment> findAllByOrderByCreatedAtDesc();
}
