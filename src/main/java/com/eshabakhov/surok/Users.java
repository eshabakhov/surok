/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok;

import com.eshabakhov.surok.user.Roles;
import com.eshabakhov.surok.user.UserNotFoundException;
import java.util.Set;

/**
 * Read access to accounts in a global or school collection.
 *
 * @since 0.0.1
 */
public interface Users extends Printable {

    @Override
    default <T> Media<T> print(final Media<T> media) throws Exception {
        return media.items("user", this.iterate());
    }

    /**
     * Whether a user belongs to this collection.
     *
     * @param user User to check
     * @return True if the user belongs to the collection
     */
    boolean contains(UserAccount user);

    /**
     * Select a page of accounts by role in this collection and case-insensitive login substring.
     *
     * @param roles Roles (empty includes all)
     * @param login Login substring
     * @param page Requested page
     * @return Selected accounts and pagination metadata
     */
    Users selection(Set<Roles.RoleEnum> roles, String login, Page page);

    /**
     * Users in this collection.
     *
     * @return Users
     */
    Iterable<UserAccount> iterate();

    /**
     * Identify user by login.
     *
     * @param login Username or email
     * @return User
     * @throws Exception if user not found
     */
    UserAccount identification(String login) throws Exception;

    /**
     * Identify user by id.
     *
     * @param id User id
     * @return User
     * @throws UserNotFoundException If the account is absent
     */
    UserAccount identification(Long id) throws UserNotFoundException;
}
