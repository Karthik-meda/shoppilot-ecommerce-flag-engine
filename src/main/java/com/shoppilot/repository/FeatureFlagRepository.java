package com.shoppilot.repository;

import com.shoppilot.model.FeatureFlag;

import java.util.List;
import java.util.Optional;

/**
 * Persistence contract for feature flag configurations.
 */
public interface FeatureFlagRepository {

    List<FeatureFlag> findAll();

    Optional<FeatureFlag> findById(String id);

    Optional<FeatureFlag> findByKey(String key);

    FeatureFlag save(FeatureFlag flag);
}
