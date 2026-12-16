/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.Printable;
import com.eshabakhov.surok.sql.ClasspathSql;
import java.util.List;
import java.util.stream.Collectors;
import org.jooq.DSLContext;

/**
 * User roles collection abstraction.
 *
 * @since 0.0.1
 */
public interface Roles extends Printable {

    @Override
    default <T> Media<T> print(final Media<T> media) throws Exception {
        return media.items("role", this.list());
    }

    /**
     * Whether this collection contains the named role.
     *
     * @param role Role to check
     * @return True when assigned
     */
    boolean contains(RoleEnum role);

    /**
     * Get all roles for user.
     *
     * @return List of user roles
     */
    List<Role> list();

    /**
     * User role enumeration.
     *
     * @since 0.0.1
     */
    enum RoleEnum {

        /** System administrator. */
        ADMIN,

        /** School director. */
        DIRECTOR,

        /** Deputy director. */
        DEPUTY_DIRECTOR,

        /** Teacher. */
        TEACHER,

        /** Student. */
        STUDENT,

        /** Visitor without an authenticated account. */
        ANONYMOUS
    }

    /**
     * PostgreSQL user roles implementation.
     *
     * <p>Manages user role assignments in PostgreSQL database.</p>
     *
     * @since 0.0.1
     */
    final class RlsPostgres implements Roles {

        /** Database context. */
        private final DSLContext ctx;

        /** User. */
        private final Long user;

        /**
         * New roles collection.
         *
         * @param ctx Database context
         * @param user User identifier
         */
        public RlsPostgres(final DSLContext ctx, final Long user) {
            this.ctx = ctx;
            this.user = user;
        }

        @Override
        public boolean contains(final RoleEnum role) {
            return this.list().stream().anyMatch(assigned -> role.name().equals(assigned.name()));
        }

        @Override
        public List<Role> list() {
            return this.ctx.resultQuery(
                new ClasspathSql("user/role/find-by-user-id.sql").text(),
                this.user
            ).fetch()
                .stream()
                .map(role -> new Role.RlPostgres(this.ctx, role.get("id", Long.class)))
                .collect(Collectors.toList());
        }
    }
}
