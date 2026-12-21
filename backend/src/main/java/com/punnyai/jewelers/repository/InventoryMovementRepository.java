package com.punnyai.jewelers.repository;
import com.punnyai.jewelers.entity.InventoryMovement;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface InventoryMovementRepository extends JpaRepository<InventoryMovement, Long> {
    List<InventoryMovement> findTop200ByOrderByCreatedAtDesc();
    List<InventoryMovement> findByInventoryItemIdOrderByCreatedAtDesc(Long inventoryItemId);
}
