package com.punnyai.jewelers.repository;
import com.punnyai.jewelers.entity.ProductMedia;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface ProductMediaRepository extends JpaRepository<ProductMedia, Long> {
    List<ProductMedia> findByProductIdOrderByDisplayOrderAscIdAsc(Long productId);
}
