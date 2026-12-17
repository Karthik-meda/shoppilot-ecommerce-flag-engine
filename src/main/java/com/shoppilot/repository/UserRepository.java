package com.shoppilot.repository;

import com.shoppilot.model.User;

import java.util.List;
import java.util.Optional;

/**
 * Persistence contract for user accounts.
 */
public interface UserRepository {

    List<User> findAll();

    Optional<User> findById(String id);

    Optional<User> findByEmailOrUserId(String emailOrUserId);

    User save(User user);
}
