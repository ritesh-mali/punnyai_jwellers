package com.punnyai.jewelers.service;

import com.punnyai.jewelers.config.AppProperties;
import com.punnyai.jewelers.entity.Notification;
import com.punnyai.jewelers.entity.User;
import com.punnyai.jewelers.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {
    private final NotificationRepository notificationRepository;
    private final AppProperties appProperties;

    @Autowired(required = false)
    private JavaMailSender mailSender;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    @Transactional
    public Notification enqueue(String idempotencyKey, User user, Notification.Channel channel,
                                String eventType, String recipient, String subject, String body) {
        if (notificationRepository.existsByIdempotencyKey(idempotencyKey)) {
            return null;
        }
        Notification.Mode mode = resolveMode(channel);
        Notification n = Notification.builder()
                .idempotencyKey(idempotencyKey)
                .user(user)
                .channel(channel)
                .mode(mode)
                .eventType(eventType)
                .recipient(recipient == null ? "" : recipient)
                .subject(subject)
                .body(body)
                .status(Notification.Status.PENDING)
                .attempts(0)
                .maxAttempts(3)
                .nextRetryAt(Instant.now())
                .build();
        n = notificationRepository.save(n);
        deliverNow(n);
        return n;
    }

    public void notifyAllChannels(String baseKey, User user, String eventType, String subject, String body) {
        if (user == null) return;
        enqueue(baseKey + ":IN_APP", user, Notification.Channel.IN_APP, eventType, user.getEmail(), subject, body);
        if (user.getEmail() != null && !user.getEmail().isBlank()) {
            enqueue(baseKey + ":EMAIL", user, Notification.Channel.EMAIL, eventType, user.getEmail(), subject, body);
        }
        if (user.getPhone() != null && !user.getPhone().isBlank()) {
            enqueue(baseKey + ":WHATSAPP", user, Notification.Channel.WHATSAPP, eventType, user.getPhone(), subject, body);
        }
    }

    private Notification.Mode resolveMode(Notification.Channel channel) {
        if (channel == Notification.Channel.IN_APP) return Notification.Mode.LIVE;
        if (channel == Notification.Channel.WHATSAPP) {
            return appProperties.getWhatsapp().isLiveConfigured() ? Notification.Mode.LIVE : Notification.Mode.SIMULATED;
        }
        if (channel == Notification.Channel.EMAIL) {
            return (mailSender != null && appProperties.getSmtp() != null && System.getenv("SMTP_HOST") != null
                    && !System.getenv("SMTP_HOST").isBlank()) ? Notification.Mode.LIVE : Notification.Mode.SIMULATED;
        }
        return Notification.Mode.SIMULATED;
    }

    @Transactional
    public void deliverNow(Notification n) {
        n.setAttempts(n.getAttempts() + 1);
        try {
            if (n.getChannel() == Notification.Channel.IN_APP) {
                n.setStatus(Notification.Status.SENT);
                n.setNextRetryAt(null);
            } else if (n.getMode() == Notification.Mode.SIMULATED) {
                log.info("[SIMULATED {}] event={} to={} subject={}", n.getChannel(), n.getEventType(), n.getRecipient(), n.getSubject());
                n.setStatus(Notification.Status.SIMULATED_SENT);
                n.setNextRetryAt(null);
            } else if (n.getChannel() == Notification.Channel.EMAIL && mailSender != null) {
                SimpleMailMessage msg = new SimpleMailMessage();
                msg.setFrom(appProperties.getSmtp().getFromEmail());
                msg.setTo(n.getRecipient());
                msg.setSubject(n.getSubject() == null ? "PUNNYAI JEWELERS" : n.getSubject());
                msg.setText(n.getBody());
                mailSender.send(msg);
                n.setStatus(Notification.Status.SENT);
                n.setNextRetryAt(null);
            } else if (n.getChannel() == Notification.Channel.WHATSAPP) {
                String url = "https://graph.facebook.com/" + appProperties.getWhatsapp().getApiVersion()
                        + "/" + appProperties.getWhatsapp().getPhoneNumberId() + "/messages";
                String safeText = n.getBody().replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
                String to = n.getRecipient().replaceAll("[^0-9]", "");
                String json = "{\"messaging_product\":\"whatsapp\",\"to\":\"" + to + "\",\"type\":\"text\",\"text\":{\"body\":\"" + safeText + "\"}}";
                HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                        .header("Authorization", "Bearer " + appProperties.getWhatsapp().getAccessToken())
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(json))
                        .build();
                HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
                if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                    n.setStatus(Notification.Status.SENT);
                    n.setNextRetryAt(null);
                } else {
                    throw new RuntimeException("WhatsApp HTTP " + resp.statusCode() + ": " + resp.body());
                }
            }
        } catch (Exception e) {
            n.setLastError(e.getMessage() != null ? e.getMessage().substring(0, Math.min(240, e.getMessage().length())) : "Delivery failed");
            if (n.getAttempts() >= n.getMaxAttempts()) {
                n.setStatus(Notification.Status.FAILED);
                n.setNextRetryAt(null);
            } else {
                n.setStatus(Notification.Status.PENDING);
                n.setNextRetryAt(Instant.now().plus((long) Math.pow(2, n.getAttempts()) * 30L, ChronoUnit.SECONDS));
            }
        }
        notificationRepository.save(n);
    }

    @Scheduled(fixedDelay = 60_000)
    @Transactional
    public void retryPending() {
        List<Notification> due = notificationRepository.findByStatusAndNextRetryAtBefore(Notification.Status.PENDING, Instant.now());
        for (Notification n : due) {
            deliverNow(n);
        }
    }
}
