/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import com.eshabakhov.surok.sql.ClasspathSql;
import java.util.List;
import org.jooq.DSLContext;

/**
 * Roles assigned to a user in one school.
 *
 * @since 0.0.1
 */
public final class RolesSchool implements Roles {

    /** Database context. */
    private final DSLContext ctx;

    /** School identifier. */
    private final long school;

    /** User identifier. */
    private final long user;

    /**
     * New school roles.
     *
     * @param ctx Database context
     * @param school School identifier
     * @param user User identifier
     */
    public RolesSchool(final DSLContext ctx, final long school, final long user) {
        this.ctx = ctx;
        this.school = school;
        this.user = user;
    }

    @Override
    public boolean contains(final RoleEnum role) {
        return new RolesPositions().contains(role) && this.ctx.resultQuery(
            new ClasspathSql("school-user/role/has.sql").text(),
            this.school, this.user, role.name()
        ).fetchOneInto(Boolean.class);
    }

    @Override
    public List<Role> list() {
        return this.ctx.resultQuery(
            new ClasspathSql("school-user/role/list.sql").text(), this.school, this.user
        ).fetch(
            row -> new RoleAssigned(row.get("id", Long.class), row.get("name", String.class))
        );
    }
}
