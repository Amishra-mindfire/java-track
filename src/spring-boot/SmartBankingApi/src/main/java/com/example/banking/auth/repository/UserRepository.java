package com.example.banking.auth.repository;

import java.util.Optional;

import com.example.banking.auth.model.AppUser;

/**
 * Data access for login accounts.
 */
public interface UserRepository {

    /**
     * @param user the login to store
     */
    void insert(AppUser user);

    /**
     * @param username login name (lower-cased email)
     * @return the login, or empty if none has that name
     */
    Optional<AppUser> findByUsername(String username);

    /**
     * @param username login name to check
     * @return true if a login with that name exists
     */
    boolean existsByUsername(String username);
}
