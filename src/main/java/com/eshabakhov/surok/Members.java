/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok;

import com.eshabakhov.surok.user.Roles;

/**
 * Accounts that belong to a group and the roles they hold within it.
 *
 * @since 0.0.1
 */
public interface Members extends Users {

    /**
     * Add an existing account to this group.
     *
     * @param user User to add
     * @return Added user
     * @throws Exception If adding fails
     */
    UserAccount add(UserAccount user) throws Exception;

    /**
     * Add an existing account and assign its role in this group atomically.
     *
     * @param account Registered account
     * @param position Local role
     * @throws Exception If membership or role assignment fails
     */
    void add(UserAccount account, Roles.RoleEnum position) throws Exception;

    /**
     * Find registered accounts by login fragment or complete email for membership.
     *
     * @param query Trimmed search term
     * @return Up to twenty candidates with their membership status in this group
     */
    Iterable<UserAccount> search(String query);

    /**
     * Remove the account from this group.
     *
     * @param id Account identifier
     */
    void remove(long id);
}
