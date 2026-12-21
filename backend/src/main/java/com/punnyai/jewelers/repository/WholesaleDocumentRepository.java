package com.punnyai.jewelers.repository;
import com.punnyai.jewelers.entity.WholesaleDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface WholesaleDocumentRepository extends JpaRepository<WholesaleDocument, Long> {
    List<WholesaleDocument> findByWholesaleProfileId(Long profileId);
}
