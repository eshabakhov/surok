/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import com.eshabakhov.surok.Accounts;
import com.eshabakhov.surok.Page;
import com.eshabakhov.surok.UserAccount;
import com.eshabakhov.surok.Users;
import com.eshabakhov.surok.sql.ClasspathSql;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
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
public final class UsersPostgres implements Accounts {

    /** Database context. */
    private final DSLContext ctx;

    /**
     * New users collection.
     *
     * @param ctx Database context
     */
    public UsersPostgres(final DSLContext ctx) {
        this.ctx = ctx;
    }

    @Override
    public boolean contains(final UserAccount user) {
        return this.ctx.resultQuery(
            new ClasspathSql("user/find-by-id.sql").text(), user.uid()
        ).fetchOne() != null;
    }

    @Override
    public Users selection(final Set<Roles.RoleEnum> roles, final String login, final Page page) {
        return new UsersSelected(
            this, this.ctx.resultQuery(
                new ClasspathSql("user/selection.sql").text(), login,
                roles.isEmpty(), roles.stream().map(Enum::name).toArray(String[]::new),
                page.limit(), (long) (page.offset() - 1) * page.limit()
            ).fetch(), page, id -> new UserAccountPostgres(this.ctx, id)
        );
    }

    @Override
    public Iterable<UserAccount> iterate() {
        return this.ctx.resultQuery(new ClasspathSql("user/list.sql").text()).fetch(
            row -> new UserAccountPostgres(this.ctx, row.get("id", Long.class))
        );
    }

    @Override
    public UserAccount register(
        final String username,
        final String password,
        final String email
    ) throws Exception {
        validEmail(email);
        validPassword(password);
        final Record inserted = this.ctx.resultQuery(
            new ClasspathSql("user/create.sql").text(), username,
            new BCryptPasswordEncoder().encode(password), email
        ).fetchOne();
        if (inserted == null) {
            throw new UserCreationException("Failed to create user");
        }
        return new UserAccountPostgres(this.ctx, inserted.get("id", Long.class));
    }

    @Override
    public UserAccount identification(final String login) throws Exception {
        final Record selected = this.ctx.resultQuery(
            new ClasspathSql("user/find-by-login.sql").text(),
            login,
            login
        ).fetchOne();
        if (selected == null) {
            throw new UserNotFoundException(String.format("User with login '%s' not found", login));
        }
        return new UserAccountPostgres(this.ctx, selected.get("id", Long.class));
    }

    @Override
    public UserAccount identification(final Long uid) throws UserNotFoundException {
        final Record selected = this.ctx.resultQuery(
            new ClasspathSql("user/find-by-id.sql").text(),
            uid
        ).fetchOne();
        if (selected == null) {
            throw new UserNotFoundException(String.format("User with id '%s' not found", uid));
        }
        return new UserAccountPostgres(this.ctx, selected.get("id", Long.class));
    }

    @Override
    public UserAccount authentication(final String login) throws Exception {
        final UserAccount user = this.identification(login);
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
    public void deactivate(final long uid) {
        this.ctx.resultQuery(
            new ClasspathSql("user/soft-delete.sql").text(),
            Instant.now().atOffset(ZoneOffset.UTC), uid
        ).execute();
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
