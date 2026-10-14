package com.example.leaveflow.service;

import com.example.leaveflow.entity.AuditEvent;
import com.example.leaveflow.entity.AuditEventAction;
import com.example.leaveflow.repository.AuditEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService {

    private static final Logger log = LoggerFactory.getLogger(AuditService.class);

    private final AuditEventRepository auditEventRepository;

    public AuditService(AuditEventRepository auditEventRepository) {
        this.auditEventRepository = auditEventRepository;
    }

    /**
     * Persists an audit event within the caller's active database transaction.
     * Guaranteed atomic with business operation.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public AuditEvent recordEvent(String actorEmail, String actorRole, AuditEventAction actionType,
                                  String entityType, Long entityId, String description) {
        AuditEvent event = new AuditEvent(actorEmail, actorRole, actionType, entityType, entityId, description);
        AuditEvent saved = auditEventRepository.save(event);
        log.info("AUDIT [{}] - Actor: {} ({}) | Action: {} | Entity: {}#{} | Description: {}",
                saved.getEventId(), actorEmail, actorRole, actionType, entityType, entityId, description);
        return saved;
    }

    @Transactional(readOnly = true)
    public Page<AuditEvent> getAuditTrail(Pageable pageable) {
        return auditEventRepository.findAllByOrderByTimestampDesc(pageable);
    }
}
