package com.punnyai.jewelers.repository;
import com.punnyai.jewelers.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
public interface CategoryRepository extends JpaRepository<Category, Long> {
    List<Category> findByActiveTrueOrderByDisplayOrderAscNameAsc();
    List<Category> findAllByOrderByDisplayOrderAscNameAsc();
    Optional<Category> findBySlug(String slug);
    List<Category> findByIsDemoTrue();
}
