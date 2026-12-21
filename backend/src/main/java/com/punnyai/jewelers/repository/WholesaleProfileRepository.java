package com.punnyai.jewelers.repository;
import com.punnyai.jewelers.entity.WholesaleProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
public interface WholesaleProfileRepository extends JpaRepository<WholesaleProfile, Long> {
    Optional<WholesaleProfile> findByUserId(Long userId);
    Optional<WholesaleProfile> findFirstByEmailIgnoreCaseOrderByIdDesc(String email);
    List<WholesaleProfile> findAllByOrderByCreatedAtDesc();
    long countByStatus(WholesaleProfile.Status status);
}
