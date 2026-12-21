/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.School;
import com.eshabakhov.surok.Schools;
import com.eshabakhov.surok.UrAccount;
import com.eshabakhov.surok.school.SlMembers;
import com.eshabakhov.surok.school.SlsFake;
import com.eshabakhov.surok.security.OaYaml;
import com.eshabakhov.surok.security.Operations;
import java.util.List;

/**
 * Representative account with one role and membership in a hypothetical school.
 * For example, {@code new UrAcRole(Roles.RoleEnum.DIRECTOR)} is inspected by normal domain rights.
 * Its identifiers describe only the in-memory model and have no database assignments.
 * Accounts with different identifiers belong to separate hypothetical schools.
 *
 * @since 0.0.1
 */
public final class UrAcRole implements UrAccount {

    /** Shared operation definitions. */
    private static final Operations OPERATIONS = new OaYaml().operations();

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
    public UrAcRole(final Roles.RoleEnum role) {
        this(1L, role);
    }

    /**
     * New representative account with an explicit identity.
     *
     * @param id Account identifier within the model
     * @param role Inspected role
     */
    public UrAcRole(final long id, final Roles.RoleEnum role) {
        this(
            id, role, new RlsFake(
                List.of(role).stream().filter(item -> item == Roles.RoleEnum.ADMIN)
                    .<Role>map(RlNamed::new).toList()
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
    private UrAcRole(final long id, final Roles.RoleEnum role, final Roles assigned) {
        this.assigned = assigned;
        this.id = id;
        this.role = role;
    }

    @Override
    public UrAccount permit(final String operation) {
        return UrAcRole.OPERATIONS.permit(operation, this);
    }

    @Override
    public UrAccount permit(final String operation, final School school) {
        return UrAcRole.OPERATIONS.permit(operation, this, school);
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
        return new AcFake(this.role);
    }

    @Override
    public Roles roles() {
        return this.assigned;
    }

    @Override
    public Schools schools() {
        final List<Role> positions;
        if (new RlsPositions().contains(this.role)) {
            positions = List.of(new RlNamed(this.role));
        } else {
            positions = List.of();
        }
        return new SlsFake(
            List.of(
                new SlMembers(
                    this.id, new UrsSingle(new UrAcRole(this.id, this.role, new RlsFake(positions)))
                )
            )
        );
    }

    @Override
    public <T> Media<T> print(final Media<T> media) {
        return media.attribute("id", this.id).with("role", this.role.name());
    }
}
