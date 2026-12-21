/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import com.eshabakhov.surok.Accounts;
import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.Printable;
import java.util.Objects;
import org.jooq.exception.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

/**
 * Personal registration that creates an account without a school.
 * Checked validation failures are unwrapped from transaction exceptions.
 *
 * @since 0.0.1
 */
public final class UserSignup implements Printable {

    /** Submitted form. */
    private final MultiValueMap<String, String> fields;

    /** Empty registration form. */
    public UserSignup() {
        this(new LinkedMultiValueMap<>());
    }

    /**
     * New registration.
     *
     * @param fields Submitted fields
     */
    public UserSignup(final MultiValueMap<String, String> fields) {
        this.fields = fields;
    }

    /**
     * Create a personal user.
     *
     * @param users Accounts available for registration
     * @throws Exception If validation or creation fails
     */
    @SuppressWarnings("PMD.PreserveStackTrace")
    public void register(final Accounts users) throws Exception {
        final String username = Objects.toString(this.fields.getFirst("username"), "").trim();
        final String password = Objects.toString(this.fields.getFirst("password"), "");
        if (username.length() < 3) {
            throw new UserCreationException("Логин должен содержать минимум 3 символа");
        }
        if (!password.equals(this.fields.getFirst("confirmPassword"))) {
            throw new UserCreationException("Пароли не совпадают");
        }
        try {
            users.register(
                username, password, Objects.toString(this.fields.getFirst("email"), "").trim()
            );
        } catch (final DuplicateKeyException exception) {
            throw new UserCreationException(
                "Пользователь с таким логином или email уже существует", exception
            );
        } catch (final DataAccessException exception) {
            if ("23505".equals(exception.sqlState())) {
                throw new UserCreationException(
                    "Пользователь с таким логином или email уже существует", exception
                );
            }
            switch (exception.getCause()) {
                case UserCreationException invalid -> throw invalid;
                case null, default -> throw exception;
            }
        }
    }

    @Override
    public <T> Media<T> print(final Media<T> media) {
        return media.with("username", Objects.toString(this.fields.getFirst("username"), ""))
            .with("email", Objects.toString(this.fields.getFirst("email"), ""));
    }
}
