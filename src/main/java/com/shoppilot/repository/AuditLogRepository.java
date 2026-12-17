package com.shoppilot.repository;

import com.shoppilot.model.AuditLog;

import java.util.List;

/**
 * Persistence contract for administrative audit logs.
 */
public interface AuditLogRepository {

    AuditLog save(AuditLog entry);

    List<AuditLog> findAll();
}
