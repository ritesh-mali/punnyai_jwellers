package com.punnyai.jewelers.repository;
import com.punnyai.jewelers.entity.Testimonial;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface TestimonialRepository extends JpaRepository<Testimonial, Long> {
    List<Testimonial> findByApprovedTrueOrderByCreatedAtDesc();
    List<Testimonial> findAllByOrderByCreatedAtDesc();
}
