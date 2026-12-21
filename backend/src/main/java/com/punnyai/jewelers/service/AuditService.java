package com.punnyai.jewelers.service;

import com.punnyai.jewelers.entity.AuditLog;
import com.punnyai.jewelers.entity.User;
import com.punnyai.jewelers.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuditService {
    private final AuditLogRepository auditLogRepository;

    public void log(User actor, String action, String entityType, String entityId, String details, String ip) {
        AuditLog entry = AuditLog.builder()
                .actorId(actor != null ? actor.getId() : null)
                .actorEmail(actor != null ? actor.getEmail() : "system")
                .actorRole(actor != null ? actor.getRole().name() : "SYSTEM")
                .action(action)
                .entityType(entityType)
                .entityId(entityId)
                .details(details)
                .ipAddress(ip)
                .build();
        auditLogRepository.save(entry);
    }

    public void log(User actor, String action, String entityType, String entityId, String details) {
        log(actor, action, entityType, entityId, details, null);
    }
}
