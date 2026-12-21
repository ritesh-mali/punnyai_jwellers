package com.punnyai.jewelers.repository;
import com.punnyai.jewelers.entity.SilverRate;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
public interface SilverRateRepository extends JpaRepository<SilverRate, Long> {
    Optional<SilverRate> findFirstByActiveTrueOrderByEffectiveFromDescIdDesc();
    List<SilverRate> findAllByOrderByEffectiveFromDescIdDesc();
}
