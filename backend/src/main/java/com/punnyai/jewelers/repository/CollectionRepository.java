package com.punnyai.jewelers.repository;
import com.punnyai.jewelers.entity.CollectionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
public interface CollectionRepository extends JpaRepository<CollectionEntity, Long> {
    List<CollectionEntity> findByActiveTrueOrderByDisplayOrderAscNameAsc();
    Optional<CollectionEntity> findBySlug(String slug);
    List<CollectionEntity> findByIsDemoTrue();
}
