/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.School;
import com.eshabakhov.surok.Schools;
import com.eshabakhov.surok.UserAccount;
import com.eshabakhov.surok.school.SchoolMembers;
import com.eshabakhov.surok.school.SchoolsFake;
import com.eshabakhov.surok.security.OpenApiYaml;
import com.eshabakhov.surok.security.Operations;
import java.util.List;

/**
 * Representative account with one role and membership in a hypothetical school.
 * For example, {@code new UserAccountRole(Roles.RoleEnum.DIRECTOR)} is inspected by normal
 * domain rights.
 * Its identifiers describe only the in-memory model and have no database assignments.
 * Accounts with different identifiers belong to separate hypothetical schools.
 *
 * @since 0.0.1
 */
public final class UserAccountRole implements UserAccount {

    /** Shared operation definitions. */
    private static final Operations OPERATIONS = new OpenApiYaml().operations();

    /** Representative account identifier. */
    private final long id;

    /** Inspected role. */
    private final Roles.RoleEnum role;

    /** Roles visible in this scope. */
    private final Roles assigned;

    /**
     * New representative account.
     *
     * @param role Inspected role
     */
    public UserAccountRole(final Roles.RoleEnum role) {
        this(1L, role);
    }

    /**
     * New representative account with an explicit identity.
     *
     * @param id Account identifier within the model
     * @param role Inspected role
     */
    public UserAccountRole(final long id, final Roles.RoleEnum role) {
        this(
            id, role, new RolesFake(
                List.of(role).stream().filter(item -> item == Roles.RoleEnum.ADMIN)
                    .<Role>map(RoleNamed::new).toList()
            )
        );
    }

    /**
     * New representative in a particular scope.
     *
     * @param id Identity
     * @param role Represented role
     * @param assigned Roles visible in the scope
     */
    private UserAccountRole(final long id, final Roles.RoleEnum role, final Roles assigned) {
        this.assigned = assigned;
        this.id = id;
        this.role = role;
    }

    @Override
    public UserAccount permit(final String operation) {
        return UserAccountRole.OPERATIONS.permit(operation, this);
    }

    @Override
    public UserAccount permit(final String operation, final School school) {
        return UserAccountRole.OPERATIONS.permit(operation, this, school);
    }

    @Override
    public Role grant(final Roles.RoleEnum position) {
        throw new UnsupportedOperationException("Representative roles are read-only");
    }

    @Override
    public void revoke(final long identity) {
        throw new UnsupportedOperationException("Representative roles are read-only");
    }

    @Override
    public long uid() {
        return this.id;
    }

    @Override
    public Account account() {
        return new AccountFake(this.role);
    }

    @Override
    public Roles roles() {
        return this.assigned;
    }

    @Override
    public Schools schools() {
        final List<Role> positions;
        if (new RolesPositions().contains(this.role)) {
            positions = List.of(new RoleNamed(this.role));
        } else {
            positions = List.of();
        }
        return new SchoolsFake(
            List.of(
                new SchoolMembers(
                    this.id, new UsersSingle(
                        new UserAccountRole(this.id, this.role, new RolesFake(positions))
                    )
                )
            )
        );
    }

    @Override
    public <T> Media<T> print(final Media<T> media) {
        return media.attribute("id", this.id).with("role", this.role.name());
    }
}
