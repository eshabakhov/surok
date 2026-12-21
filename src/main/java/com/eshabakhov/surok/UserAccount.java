/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok;

import com.eshabakhov.surok.user.Account;
import com.eshabakhov.surok.user.Role;
import com.eshabakhov.surok.user.Roles;

/**
 * User with a registered account, independently of the current login session.
 * For example, school membership can reference this user without accepting anonymous visitors.
 *
 * @since 0.0.1
 */
public interface UserAccount extends User {

    /**
     * Permit an operation using current global role assignments.
     *
     * @param operation Identifier declared in the operation catalog
     * @return Account after authorization
     * @throws Exception If the operation catalog cannot be read
     */
    UserAccount permit(String operation) throws Exception;

    /**
     * Permit an operation using current global and target-school role assignments.
     *
     * @param operation Identifier declared in the operation catalog
     * @param school Target school
     * @return Account after authorization
     * @throws Exception If the operation catalog cannot be read
     */
    UserAccount permit(String operation, School school) throws Exception;

    /**
     * Assign a role within this account's scope.
     *
     * @param role Requested role
     * @return Created assignment
     * @throws Exception If assignment fails
     */
    Role grant(Roles.RoleEnum role) throws Exception;

    /**
     * Revoke an assignment belonging to this account in its current scope.
     *
     * @param identity Assignment identifier
     * @throws Exception If revocation fails
     */
    void revoke(long identity) throws Exception;

    /**
     * Registered user identifier.
     *
     * @return User identifier
     */
    long uid();

    /**
     * Account details.
     *
     * @return Registered account
     */
    Account account();

    /**
     * Schools available to this user.
     *
     * @return User's schools
     */
    Schools schools();
}
