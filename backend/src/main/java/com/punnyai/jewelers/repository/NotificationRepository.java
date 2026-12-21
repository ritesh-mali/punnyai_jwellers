package com.punnyai.jewelers.repository;
import com.punnyai.jewelers.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.List;
public interface NotificationRepository extends JpaRepository<Notification, Long> {
    boolean existsByIdempotencyKey(String idempotencyKey);
    List<Notification> findByUserIdAndChannelOrderByCreatedAtDesc(Long userId, Notification.Channel channel);
    List<Notification> findTop100ByOrderByCreatedAtDesc();
    List<Notification> findByStatusAndNextRetryAtBefore(Notification.Status status, Instant cutoff);
}
