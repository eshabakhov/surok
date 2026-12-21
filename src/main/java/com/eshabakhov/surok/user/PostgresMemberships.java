/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import com.eshabakhov.surok.Members;
import com.eshabakhov.surok.Page;
import com.eshabakhov.surok.UrAccount;
import com.eshabakhov.surok.Users;
import com.eshabakhov.surok.sql.ClasspathSql;
import java.util.List;
import java.util.Set;
import org.jooq.DSLContext;
import org.jooq.Record;

/**
 * Accounts enrolled in one school, with their local roles.
 *
 * @since 0.0.1
 */
public final class PostgresMemberships implements Members {

    /** Database context. */
    private final DSLContext ctx;

    /** School identifier. */
    private final long sid;

    /**
     * Memberships of the specified school.
     *
     * @param ctx Database context
     * @param sid School identifier
     */
    public PostgresMemberships(final DSLContext ctx, final long sid) {
        this.ctx = ctx;
        this.sid = sid;
    }

    @Override
    public boolean contains(final UrAccount user) {
        return this.ctx.resultQuery(
            new ClasspathSql("school-user/contains.sql").text(), this.sid, user.uid()
        ).fetchOneInto(Boolean.class);
    }

    @Override
    public UrAccount add(final UrAccount user) throws Exception {
        final Record added = this.ctx.resultQuery(
            new ClasspathSql("school-user/add.sql").text(), this.sid, user.uid()
        ).fetchOne();
        if (added == null) {
            throw new UserNotFoundException("User or school not found");
        }
        return this.account(user.uid());
    }

    @Override
    public void add(final UrAccount account, final Roles.RoleEnum position) throws Exception {
        this.ctx.transaction(
            configuration -> new PostgresMemberships(configuration.dsl(), this.sid)
                .add(account).grant(position)
        );
    }

    @Override
    public Users selection(final Set<Roles.RoleEnum> roles, final String login, final Page page) {
        return new UrsSelected(
            this, this.ctx.resultQuery(
                new ClasspathSql("school-user/selection.sql").text(), this.sid, login,
                roles.isEmpty(), roles.stream().map(Enum::name).toArray(String[]::new),
                page.limit(), (long) (page.offset() - 1) * page.limit()
            ).fetch(), page, this::account
        );
    }

    @Override
    public Iterable<UrAccount> iterate() {
        return this.ctx.resultQuery(
            new ClasspathSql("school-user/list.sql").text(), this.sid
        ).fetch(row -> this.account(row.get("id", Long.class)));
    }

    @Override
    public UrAccount identification(final String login) throws Exception {
        return this.member(new UrsPostgres(this.ctx).identification(login));
    }

    @Override
    public UrAccount identification(final Long uid) throws UserNotFoundException {
        return this.member(new UrsPostgres(this.ctx).identification(uid));
    }

    @Override
    public List<UrAccount> search(final String query) {
        final List<UrAccount> accounts;
        if (query.isEmpty()) {
            accounts = List.of();
        } else {
            accounts = this.ctx.resultQuery(
                new ClasspathSql("user/search.sql").text(), this.sid, query, query, query, query
            ).fetch(
                row -> new UrCandidate(
                    new UrAcPostgres(this.ctx, row.get("id", Long.class)),
                    row.get("username", String.class),
                    row.get("enrolled", Boolean.class)
                )
            );
        }
        return accounts;
    }

    @Override
    public void remove(final long uid) {
        this.ctx.resultQuery(
            new ClasspathSql("school-user/remove.sql").text(), this.sid, uid
        ).execute();
    }

    private UrAccount member(final UrAccount user) throws UserNotFoundException {
        if (!this.contains(user)) {
            throw new UserNotFoundException(
                String.format("User with id '%s' not found", user.uid())
            );
        }
        return new UrAcSchool(user, this.ctx, this.sid);
    }

    private UrAccount account(final long id) {
        return new UrAcSchool(new UrAcPostgres(this.ctx, id), this.ctx, this.sid);
    }
}
