/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok;

import com.eshabakhov.surok.user.Roles;
import com.eshabakhov.surok.user.UserNotFoundException;
import java.util.Set;

/**
 * Users collection abstraction.
 *
 * @since 0.0.1
 */
@SuppressWarnings("PMD.TooManyMethods")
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
    boolean contains(UrAccount user);

    /**
     * Adds an existing user to a school collection.
     *
     * @param user User to add
     * @return Added user
     * @throws Exception If adding fails
     */
    UrAccount add(UrAccount user) throws Exception;

    /**
     * Enroll an existing account and assign its school position atomically.
     *
     * @param account Registered account
     * @param position Local role
     * @throws Exception If membership or role assignment fails
     */
    void add(UrAccount account, Roles.RoleEnum position) throws Exception;

    /**
     * Find registered accounts by login fragment or complete email for school enrollment.
     *
     * @param query Trimmed search term
     * @return Up to twenty candidates with their membership in this school
     */
    Iterable<UrAccount> search(String query);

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
    Iterable<UrAccount> iterate();

    /**
     * Removes user by id.
     *
     * @param id User id
     * @throws Exception if user not found
     */
    void remove(Long id) throws Exception;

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
