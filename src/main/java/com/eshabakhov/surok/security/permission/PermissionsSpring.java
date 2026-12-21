/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.security.permission;

import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.UserAccount;
import com.eshabakhov.surok.security.Operation;
import com.eshabakhov.surok.security.Operations;
import com.eshabakhov.surok.user.UserAnonymous;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.stream.StreamSupport;
import org.springframework.web.bind.annotation.RequestMethod;

/**
 * Permissions evaluated for the selected audience.
 * For example, select the current account to filter its OpenAPI description.
 *
 * @since 0.0.1
 */
public final class PermissionsSpring implements Permissions {

    /** Operations shared by Swagger and the matrix. */
    private final Operations catalog;

    /** Locale for role titles. */
    private final Locale locale;

    /** Operation evaluation for the selected audience. */
    private final Predicate<Operation> access;

    /**
     * New anonymous catalog.
     *
     * @param catalog Application operations
     * @param locale Locale for role titles
     */
    public PermissionsSpring(final Operations catalog, final Locale locale) {
        this(catalog, locale, operation -> operation.permission(new UserAnonymous()).allows());
    }

    /**
     * New catalog with a bound audience.
     *
     * @param catalog Application operations
     * @param locale Locale for role titles
     * @param access Operation evaluation
     */
    private PermissionsSpring(
        final Operations catalog, final Locale locale, final Predicate<Operation> access
    ) {
        this.catalog = catalog;
        this.locale = locale;
        this.access = access;
    }

    @Override
    public Permissions selection(final UserAccount actor) {
        return new PermissionsSpring(
            this.catalog, this.locale,
            operation -> operation.permission(actor, actor.schools()).allows()
        );
    }

    @Override
    public boolean allows(final String path, final RequestMethod method) {
        return StreamSupport.stream(this.catalog.iterate().spliterator(), false).filter(
            operation -> path.equals(operation.path()) && method == operation.method()
        ).anyMatch(this.access);
    }

    @Override
    public <T> Media<T> print(final Media<T> media) throws Exception {
        return media.with("operations", new OperationsMatrix(this.catalog, this.locale));
    }
}
