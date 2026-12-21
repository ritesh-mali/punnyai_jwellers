package com.punnyai.jewelers.repository;
import com.punnyai.jewelers.entity.InventoryItem;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;
public interface InventoryItemRepository extends JpaRepository<InventoryItem, Long> {
    List<InventoryItem> findByProductId(Long productId);
    Optional<InventoryItem> findByProductIdAndVariantIsNull(Long productId);
    Optional<InventoryItem> findByProductIdAndVariantId(Long productId, Long variantId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM InventoryItem i WHERE i.id = :id")
    Optional<InventoryItem> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM InventoryItem i WHERE i.product.id = :productId AND i.variant IS NULL")
    Optional<InventoryItem> findBaseForUpdate(@Param("productId") Long productId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM InventoryItem i WHERE i.product.id = :productId AND i.variant.id = :variantId")
    Optional<InventoryItem> findVariantForUpdate(@Param("productId") Long productId, @Param("variantId") Long variantId);
}
