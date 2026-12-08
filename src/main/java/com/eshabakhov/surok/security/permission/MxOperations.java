/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.security.permission;

import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.PrItems;
import com.eshabakhov.surok.Printable;
import com.eshabakhov.surok.UrAccount;
import com.eshabakhov.surok.security.Operation;
import com.eshabakhov.surok.security.Operations;
import com.eshabakhov.surok.user.Roles;
import com.eshabakhov.surok.user.UrAcRole;
import com.eshabakhov.surok.user.UrAnonymous;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.stream.StreamSupport;
import org.springframework.web.bind.annotation.RequestMethod;

/**
 * Role access matrix for the documented application operations.
 * For example, printing the matrix compares access in an actor's own and another school.
 *
 * @since 0.0.1
 */
public final class MxOperations implements PermissionMatrix {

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
    public MxOperations(final Operations catalog, final Locale locale) {
        this.catalog = catalog;
        this.locale = locale;
    }

    @Override
    public <T> Media<T> print(final Media<T> media) throws Exception {
        final List<Operation> operations = StreamSupport.stream(
            this.catalog.iterate().spliterator(), false
        ).filter(
            item -> item.path().matches("/|.*[^/]")
        ).filter(
            item -> item.method() != RequestMethod.GET
                || !item.path().matches(".*/(create|edit|fragment)$")
        ).toList();
        final List<Printable> rows = new ArrayList<>(operations.size());
        for (final Operation operation : operations) {
            final List<Printable> cells = new ArrayList<>(Roles.RoleEnum.values().length);
            for (final Roles.RoleEnum role : Roles.RoleEnum.values()) {
                final Permission own;
                final Permission external;
                if (role == Roles.RoleEnum.ANONYMOUS) {
                    own = operation.permission(new UrAnonymous());
                    external = own;
                } else {
                    final UrAccount actor = new UrAcRole(1L, role);
                    own = operation.permission(actor, actor.schools());
                    external = operation.permission(actor, new UrAcRole(2L, role).schools());
                }
                final boolean allowed = own.allows();
                final String scope;
                if (allowed && external.allows()) {
                    scope = "all";
                } else if (allowed) {
                    scope = "school";
                } else {
                    scope = "denied";
                }
                cells.add(
                    new Printable() {
                        @Override
                        public <V> Media<V> print(final Media<V> target) {
                            return target.with("role", role.name()).with(
                                "title", ResourceBundle.getBundle(
                                    "localization.roles", MxOperations.this.locale
                                ).getString(role.name())
                            ).with("scope", scope);
                        }
                    }
                );
            }
            rows.add(
                new Printable() {
                    @Override
                    public <V> Media<V> print(final Media<V> target) throws Exception {
                        return operation.print(target).with("access", new PrItems("grant", cells));
                    }
                }
            );
        }
        return media.items("operation", rows);
    }
}
