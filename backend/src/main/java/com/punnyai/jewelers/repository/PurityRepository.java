package com.punnyai.jewelers.repository;
import com.punnyai.jewelers.entity.Purity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
public interface PurityRepository extends JpaRepository<Purity, Long> {
    List<Purity> findByActiveTrueOrderByFinenessDesc();
    Optional<Purity> findByCode(String code);
}
