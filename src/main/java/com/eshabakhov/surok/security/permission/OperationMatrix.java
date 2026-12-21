/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.security.permission;

import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.security.Operation;
import com.eshabakhov.surok.user.Roles;
import com.eshabakhov.surok.user.RolesMatrix;
import java.util.Locale;
import java.util.function.Supplier;
import org.springframework.web.bind.annotation.RequestMethod;

/**
 * An operation with its access scope for every role in the permission matrix.
 * For example, printing an operation distinguishes global access from school membership.
 *
 * @since 0.0.1
 */
public final class OperationMatrix implements Operation {

    /** Described operation. */
    private final Operation origin;

    /** Requested language for role titles. */
    private final Locale locale;

    /**
     * New matrix operation.
     *
     * @param origin Described operation
     * @param locale Requested language for role titles
     */
    public OperationMatrix(final Operation origin, final Locale locale) {
        this.origin = origin;
        this.locale = locale;
    }

    @Override
    public String identifier() {
        return this.origin.identifier();
    }

    @Override
    public String path() {
        return this.origin.path();
    }

    @Override
    public RequestMethod method() {
        return this.origin.method();
    }

    @Override
    public Permission permission(final Roles global) {
        return this.origin.permission(global);
    }

    @Override
    public Permission permission(final Roles global, final Supplier<Roles> local) {
        return this.origin.permission(global, local);
    }

    @Override
    public <T> Media<T> print(final Media<T> media) throws Exception {
        return this.origin.print(
            media
        ).with("access", new RolesMatrix(this.origin, this.locale));
    }
}
