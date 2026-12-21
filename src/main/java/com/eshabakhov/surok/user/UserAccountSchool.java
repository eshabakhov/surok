/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.School;
import com.eshabakhov.surok.Schools;
import com.eshabakhov.surok.UserAccount;
import com.eshabakhov.surok.sql.ClasspathSql;
import org.jooq.DSLContext;
import org.jooq.Record;

/**
 * An account whose role assignments belong to one school.
 *
 * @since 0.0.1
 */
final class UserAccountSchool implements UserAccount {

    /** Registered account. */
    private final UserAccount origin;

    /** Database for local assignments. */
    private final DSLContext ctx;

    /** School identifier. */
    private final long school;

    /**
     * New school membership.
     *
     * @param origin Global account
     * @param ctx Database
     * @param school School identifier
     */
    UserAccountSchool(final UserAccount origin, final DSLContext ctx, final long school) {
        this.origin = origin;
        this.ctx = ctx;
        this.school = school;
    }

    @Override
    public UserAccount permit(final String operation) throws Exception {
        this.origin.permit(operation);
        return this;
    }

    @Override
    public UserAccount permit(final String operation, final School target) throws Exception {
        this.origin.permit(operation, target);
        return this;
    }

    @Override
    public Role grant(final Roles.RoleEnum role) throws Exception {
        if (!new RolesPositions().contains(role)) {
            throw new RoleAssignmentException("Only school roles can be assigned within a school");
        }
        final Record created = this.ctx.resultQuery(
            new ClasspathSql("school-user/role/create.sql").text(),
            this.school, this.uid(), role.name()
        ).fetchOne();
        if (created == null) {
            throw new RoleGrantException("User is not a member of the school");
        }
        return new RoleAssigned(created.get("id", Long.class), role.name());
    }

    @Override
    public void revoke(final long identity) {
        this.ctx.resultQuery(
            new ClasspathSql("school-user/role/remove.sql").text(),
            identity, this.school, this.uid()
        ).execute();
    }

    @Override
    public long uid() {
        return this.origin.uid();
    }

    @Override
    public Account account() {
        return this.origin.account();
    }

    @Override
    public Roles roles() {
        return new RolesSchool(this.ctx, this.school, this.uid());
    }

    @Override
    public Schools schools() {
        return this.origin.schools();
    }

    @Override
    public <T> Media<T> print(final Media<T> media) throws Exception {
        return this.origin.print(media);
    }
}
