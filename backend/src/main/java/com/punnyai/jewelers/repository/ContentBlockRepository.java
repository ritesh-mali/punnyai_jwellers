package com.punnyai.jewelers.repository;
import com.punnyai.jewelers.entity.ContentBlock;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface ContentBlockRepository extends JpaRepository<ContentBlock, Long> {
    Optional<ContentBlock> findByBlockKey(String blockKey);
}
