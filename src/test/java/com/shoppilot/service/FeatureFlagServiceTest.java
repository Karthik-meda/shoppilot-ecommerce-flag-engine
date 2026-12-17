package com.shoppilot.service;

import com.shoppilot.config.AppConfig;
import com.shoppilot.enums.LogicalOperator;
import com.shoppilot.enums.RuleOperator;
import com.shoppilot.enums.RuleType;
import com.shoppilot.enums.UserRole;
import com.shoppilot.model.AuditLog;
import com.shoppilot.model.RuleConfig;
import com.shoppilot.model.RuleConfig.RuleCondition;
import com.shoppilot.repository.JsonAuditLogRepository;
import com.shoppilot.repository.JsonFeatureFlagRepository;
import com.shoppilot.rules.FeatureEvaluator;
import com.shoppilot.rules.FeatureEvaluator.EvaluationResult;
import com.shoppilot.service.AuthService.UserProfile;
import com.shoppilot.service.FeatureFlagService.FlagRequest;
import com.shoppilot.service.FeatureFlagService.FlagView;
import com.shoppilot.service.FeatureFlagService.PreviewRequest;
import com.shoppilot.util.JsonFileStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FeatureFlagServiceTest {

    @TempDir
    Path tempDir;

    private JsonFeatureFlagRepository flagRepo;
    private JsonAuditLogRepository auditRepo;
    private FeatureFlagService flagService;
    private UserProfile admin;

    @BeforeEach
    void setUp() {
        JsonFileStore store = new JsonFileStore(AppConfig.createObjectMapper());
        flagRepo = new JsonFeatureFlagRepository(tempDir, store);
        auditRepo = new JsonAuditLogRepository(tempDir, store);
        flagService = new FeatureFlagService(flagRepo, new FeatureEvaluator(), auditRepo);
        flagService.ensureDefaultFlags();
        admin = new UserProfile(
                "admin-1", "ShopPilot Admin", "admin@shoppilot.local",
                UserRole.ADMIN, null, null, null, true
        );
    }

    @Test
    void createAndUpdateFlag_persistsRulesRecordsAuditAndRejectsDuplicates() {
        FlagView created = flagService.createFlag(new FlagRequest(
                "FESTIVE_SALE",
                "Festive Sale Banner",
                "Shows festive discount badge for qualifying orders",
                true,
                new RuleConfig(
                        LogicalOperator.AND,
                        List.of(new RuleCondition(RuleType.MIN_ORDER_AMOUNT, RuleOperator.GTE, "1500")),
                        List.of()
                )
        ), admin);

        assertEquals("FESTIVE_SALE", created.key());
        assertThrows(ConflictException.class, () -> flagService.createFlag(
                new FlagRequest("festive_sale", "Dup", "", true, null), admin
        ));

        FlagView toggledOff = flagService.updateFlag(created.id(), new FlagRequest(
                null, null, null, false, null
        ), admin);
        assertFalse(toggledOff.enabled());

        EvaluationResult previewOff = flagService.previewFlag("FESTIVE_SALE",
                new PreviewRequest("c1", null, new BigDecimal("2000"), "Hyderabad"));
        assertFalse(previewOff.enabled());

        List<AuditLog> logs = auditRepo.findAll();
        assertEquals(2, logs.size());
        assertEquals("TOGGLE_FLAG", logs.get(0).getAction());
        assertEquals("CREATE_FLAG", logs.get(1).getAction());

        // Simulate server restart by reloading repositories from disk.
        JsonFileStore store = new JsonFileStore(AppConfig.createObjectMapper());
        JsonFeatureFlagRepository reloadedFlags = new JsonFeatureFlagRepository(tempDir, store);
        JsonAuditLogRepository reloadedAudit = new JsonAuditLogRepository(tempDir, store);
        assertEquals(5, reloadedFlags.findAll().size());
        assertFalse(reloadedFlags.findByKey("FESTIVE_SALE").orElseThrow().isEnabled());
        assertEquals(2, reloadedAudit.findAll().size());
    }

    @Test
    void previewFlag_explainsTrueAndFalseEvaluation() {
        EvaluationResult hydResult = flagService.previewFlag("EXPRESS_DELIVERY",
                new PreviewRequest("c1", null, BigDecimal.ZERO, "Hyderabad"));
        assertTrue(hydResult.enabled());
        assertTrue(hydResult.reason().contains("Enabled"));

        EvaluationResult puneResult = flagService.previewFlag("EXPRESS_DELIVERY",
                new PreviewRequest("c1", null, BigDecimal.ZERO, "Pune"));
        assertFalse(puneResult.enabled());
        assertTrue(puneResult.reason().contains("Disabled"));
    }
}
