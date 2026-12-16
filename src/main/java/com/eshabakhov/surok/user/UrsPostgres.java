/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import com.eshabakhov.surok.Page;
import com.eshabakhov.surok.UrAccount;
import com.eshabakhov.surok.Users;
import com.eshabakhov.surok.page.ResponsePage;
import com.eshabakhov.surok.sql.ClasspathSql;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.jooq.Result;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/**
 * PostgreSQL users implementation.
 *
 * @since 0.0.1
 */
public final class UrsPostgres implements Users {

    /** Database context. */
    private final DSLContext ctx;

    /** School ID. */
    private final Long sid;

    /**
     * New users collection.
     *
     * @param ctx Database context
     */
    public UrsPostgres(final DSLContext ctx) {
        this(ctx, null);
    }

    /**
     * New users collection scoped to a school.
     *
     * @param ctx Database context
     * @param sid School identifier
     */
    public UrsPostgres(final DSLContext ctx, final Long sid) {
        this.ctx = ctx;
        this.sid = sid;
    }

    @Override
    public boolean contains(final UrAccount user) {
        final boolean found;
        if (this.sid == null) {
            found = this.ctx.resultQuery(
                new ClasspathSql("user/find-by-id.sql").text(), user.uid()
            ).fetchOne() != null;
        } else {
            found = this.ctx.resultQuery(
                new ClasspathSql("school-user/contains.sql").text(), this.sid, user.uid()
            ).fetchOneInto(Boolean.class);
        }
        return found;
    }

    @Override
    public UrAccount add(final UrAccount user) throws Exception {
        if (this.sid == null) {
            throw new IllegalStateException("A school is required to add a user");
        }
        final Record added = this.ctx.resultQuery(
            new ClasspathSql("school-user/add.sql").text(), this.sid, user.uid()
        ).fetchOne();
        if (added == null) {
            throw new UserNotFoundException("User or school not found");
        }
        return this.account(user.uid());
    }

    @Override
    public Users selection(final Set<Roles.RoleEnum> roles, final String login, final Page page) {
        final String[] positions = roles.stream().map(Enum::name).toArray(String[]::new);
        final long skip = (long) (page.offset() - 1) * page.limit();
        final Result<Record> rows;
        if (this.sid == null) {
            rows = this.ctx.resultQuery(
                new ClasspathSql("user/selection.sql").text(), login,
                roles.isEmpty(), positions, page.limit(), skip
            ).fetch();
        } else {
            rows = this.ctx.resultQuery(
                new ClasspathSql("school-user/selection.sql").text(), this.sid, login,
                roles.isEmpty(), positions, page.limit(), skip
            ).fetch();
        }
        return new UrsSelected(
            this,
            rows.stream().filter(row -> row.get("id") != null).<UrAccount>map(
                row -> new UrAcListed(
                    this.account(row.get("id", Long.class)),
                    row.get("username", String.class),
                    Arrays.stream(row.get("roles", String[].class))
                        .map(Roles.RoleEnum::valueOf).map(RlNamed::new).toList()
                )
            ).toList(),
            new ResponsePage(page, rows.getFirst().get("total", Integer.class))
        );
    }

    @Override
    public Iterable<UrAccount> iterate() {
        final List<UrAccount> users;
        if (this.sid == null) {
            users = this.ctx.resultQuery(new ClasspathSql("user/list.sql").text()).fetch(
                row -> new UrAcPostgres(this.ctx, row.get("id", Long.class))
            );
        } else {
            users = this.ctx.resultQuery(
                new ClasspathSql("school-user/list.sql").text(), this.sid
            ).fetch(row -> this.account(row.get("id", Long.class)));
        }
        return users;
    }

    @Override
    public UrAccount register(
        final String username,
        final String password,
        final String email
    ) throws Exception {
        validEmail(email);
        validPassword(password);
        return this.ctx.transactionResult(
            conf -> {
                final DSLContext ttx = conf.dsl();
                final Record inserted = ttx.resultQuery(
                    new ClasspathSql("user/create.sql").text(),
                    username, new BCryptPasswordEncoder().encode(password),
                    email
                ).fetchOne();
                if (inserted == null) {
                    throw new UserCreationException("Failed to create user");
                }
                final UrAccount user = new UrAcPostgres(ttx, inserted.get("id", Long.class));
                if (this.sid != null) {
                    new UrsPostgres(ttx, this.sid).add(user).grant(Roles.RoleEnum.STUDENT);
                }
                return this.account(user.uid());
            }
        );
    }

    @Override
    public UrAccount identification(final String login) throws Exception {
        final Record selected = this.ctx.resultQuery(
            new ClasspathSql("user/find-by-login.sql").text(),
            login,
            login
        ).fetchOne();
        if (selected == null) {
            throw new UserNotFoundException(String.format("User with login '%s' not found", login));
        }
        final UrAccount found = this.account(selected.get("id", Long.class));
        if (this.sid != null && !this.contains(found)) {
            throw new UserNotFoundException(String.format("User with login '%s' not found", login));
        }
        return found;
    }

    @Override
    public UrAccount identification(final Long uid) throws UserNotFoundException {
        final Record selected = this.ctx.resultQuery(
            new ClasspathSql("user/find-by-id.sql").text(),
            uid
        ).fetchOne();
        if (selected == null) {
            throw new UserNotFoundException(String.format("User with id '%s' not found", uid));
        }
        final UrAccount found = this.account(selected.get("id", Long.class));
        if (this.sid != null && !this.contains(found)) {
            throw new UserNotFoundException(String.format("User with id '%s' not found", uid));
        }
        return found;
    }

    @Override
    public UrAccount authentication(final String login) throws Exception {
        final UrAccount user = this.identification(login);
        final OffsetDateTime time = Instant.now().atOffset(ZoneOffset.UTC);
        final Result<Record> selected = this.ctx.resultQuery(
            new ClasspathSql("login-attempt/find-recent-failures.sql").text(),
            user.uid(),
            time.minus(Duration.ofMinutes(5)),
            time,
            false
        ).fetch();
        if (selected.size() > 5) {
            throw new UserLockedException(String.format("User %s is locked", login));
        }
        return user;
    }

    @Override
    public void remove(final Long uid) throws Exception {
        if (this.sid == null) {
            this.ctx.resultQuery(
                new ClasspathSql("user/soft-delete.sql").text(),
                Instant.now().atOffset(ZoneOffset.UTC), uid
            ).execute();
        } else {
            this.ctx.resultQuery(
                new ClasspathSql("school-user/remove.sql").text(), this.sid, uid
            ).execute();
        }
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
    public void add(final UrAccount account, final Roles.RoleEnum position) throws Exception {
        this.ctx.transaction(
            configuration -> new UrsPostgres(configuration.dsl(), this.sid)
                .add(account).grant(position)
        );
    }

    private UrAccount account(final long id) {
        UrAccount account = new UrAcPostgres(this.ctx, id);
        if (this.sid != null) {
            account = new UrAcSchool(account, this.ctx, this.sid);
        }
        return account;
    }

    private static void validEmail(final String email) throws UserCreationException {
        if (email == null) {
            throw new UserCreationException("Получен пустой email");
        }
        if (!email.matches("^[\\w-.]+@[\\w-]+\\.[a-zA-Z]{2,}$")) {
            throw new UserCreationException("Email введен некорректно");
        }
    }

    private static void validPassword(final String password) throws UserCreationException {
        if (password == null) {
            throw new UserCreationException("Получен пустой пароль");
        }
        if (password.length() < 8) {
            throw new UserCreationException("Длина пароля меньше 8 символов");
        }
        if (password.chars().noneMatch(Character::isDigit)) {
            throw new UserCreationException("Пароль должен содержать хотя бы одну цифру");
        }
        if (password.chars().noneMatch(Character::isLowerCase)) {
            throw new UserCreationException("Пароль должен содержать хотя бы одну строчную букву");
        }
        if (password.chars().noneMatch(Character::isUpperCase)) {
            throw new UserCreationException("Пароль должен содержать хотя бы одну заглавную букву");
        }
        if (password.chars().noneMatch(
            c -> "!@#$%^&*()_+-=[]{};':\"\\|,.<>/?".indexOf(c) >= 0
        )) {
            throw new UserCreationException("Пароль должен содержать хотя бы один спец. символ");
        }
    }
}
