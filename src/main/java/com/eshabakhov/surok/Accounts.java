/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok;

import com.eshabakhov.surok.user.UserNotFoundException;

/**
 * Registration and lookup of user accounts.
 * For example, identify an existing account before enrolling it in a school.
 *
 * @since 0.0.1
 */
public interface Accounts {

    /**
     * Register new user.
     *
     * @param username User to create
     * @param password User to create
     * @param email User to create
     * @return Created user
     * @throws Exception if creation fails
     */
    UrAccount register(
        String username,
        String password,
        String email
    ) throws Exception;

    /**
     * Identify user by login.
     *
     * @param login Username or email
     * @return User
     * @throws Exception if user not found
     */
    UrAccount identification(String login) throws Exception;

    /**
     * Identify user by id.
     *
     * @param id User id
     * @return User
     * @throws UserNotFoundException If the account is absent
     */
    UrAccount identification(Long id) throws UserNotFoundException;

    /**
     * Authenticate user by login.
     *
     * @param login Username or email
     * @return User
     * @throws Exception If authentication fails
     */
    UrAccount authentication(String login) throws Exception;
}
