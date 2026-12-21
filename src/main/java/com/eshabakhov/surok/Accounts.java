/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok;

/**
 * Registered accounts across all schools.
 *
 * @since 0.0.1
 */
public interface Accounts extends Users {

    /**
     * Register an account without school membership.
     *
     * @param username Login name
     * @param password Password
     * @param email Email address
     * @return Created user
     * @throws Exception if creation fails
     */
    UserAccount register(
        String username,
        String password,
        String email
    ) throws Exception;

    /**
     * Authenticate user by login.
     *
     * @param login Username or email
     * @return User
     * @throws Exception If authentication fails
     */
    UserAccount authentication(String login) throws Exception;

    /**
     * Deactivate the account and revoke its sessions.
     *
     * @param id Account identifier
     */
    void deactivate(long id);
}
