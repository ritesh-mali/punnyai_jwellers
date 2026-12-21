package com.punnyai.jewelers.repository;
import com.punnyai.jewelers.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import java.util.List;
import java.util.Optional;
public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {
    Optional<Product> findBySlug(String slug);
    Optional<Product> findBySku(String sku);
    List<Product> findByIsDemoTrue();
    List<Product> findByStatusAndCategoryIdAndIdNot(Product.Status status, Long categoryId, Long id);
    long countByStatus(Product.Status status);
    long countByIsDemoTrue();
}
