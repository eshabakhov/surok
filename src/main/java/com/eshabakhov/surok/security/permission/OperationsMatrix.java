/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.security.permission;

import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.security.Operation;
import com.eshabakhov.surok.security.Operations;
import java.util.Locale;
import java.util.stream.StreamSupport;
import org.springframework.web.bind.annotation.RequestMethod;

/**
 * Documented operations presented in the role access matrix.
 * For example, form and fragment routes are omitted while their resource operations remain.
 *
 * @since 0.0.1
 */
public final class OperationsMatrix implements Operations {

    /** Documented operations. */
    private final Operations catalog;

    /** Requested language for role titles. */
    private final Locale locale;

    /**
     * New operation matrix.
     *
     * @param catalog Documented operations
     * @param locale Requested language for role titles
     */
    public OperationsMatrix(final Operations catalog, final Locale locale) {
        this.catalog = catalog;
        this.locale = locale;
    }

    @Override
    public Iterable<Operation> iterate() {
        return StreamSupport.stream(this.catalog.iterate().spliterator(), false).filter(
            item -> item.path().matches("/|.*[^/]")
        ).filter(
            item -> item.method() != RequestMethod.GET
                || !item.path().matches(".*/(create|edit|fragment)$")
        ).<Operation>map(
            operation -> new OperationMatrix(operation, this.locale)
        ).toList();
    }

    @Override
    public <T> Media<T> print(final Media<T> media) throws Exception {
        return media.items("operation", this.iterate());
    }
}
