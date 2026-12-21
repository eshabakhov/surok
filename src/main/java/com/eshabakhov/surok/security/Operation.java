/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.security;

import com.eshabakhov.surok.Printable;
import com.eshabakhov.surok.School;
import com.eshabakhov.surok.Schools;
import com.eshabakhov.surok.User;
import com.eshabakhov.surok.UserAccount;
import com.eshabakhov.surok.security.permission.Permission;
import com.eshabakhov.surok.security.permission.PermissionAnyOf;
import com.eshabakhov.surok.user.Roles;
import com.eshabakhov.surok.user.UserNotFoundException;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.StreamSupport;
import org.springframework.web.bind.annotation.RequestMethod;

/**
 * HTTP operation that binds its declarations to a caller.
 * For example, creation covers both a JSON document and a browser form.
 *
 * @since 0.0.1
 */
public interface Operation extends Printable {

    /**
     * Stable operation identifier.
     *
     * @return Identifier declared in the document
     */
    String identifier();

    /**
     * Route template.
     *
     * @return HTTP path
     */
    String path();

    /**
     * Request method.
     *
     * @return HTTP method
     */
    RequestMethod method();

    /**
     * Evaluate the listed roles without a school context.
     *
     * @param actor Visitor, possibly anonymous
     * @return Global permission
     */
    default Permission permission(final User actor) {
        return () -> this.permission(actor.roles()).allows();
    }

    /**
     * Evaluate global role assignments, including anonymous access.
     *
     * @param global Current global roles
     * @return Global permission
     */
    Permission permission(Roles global);

    /**
     * Evaluate global and target-school role assignments.
     *
     * @param global Current global roles
     * @param local Roles of this member in the target school, empty for a nonmember
     * @return Permission for the target school
     */
    Permission permission(Roles global, Supplier<Roles> local);

    /**
     * Evaluate the listed roles in the target school.
     *
     * @param actor Acting account
     * @param school Target school
     * @return Permission for this school
     */
    default Permission permission(final UserAccount actor, final School school) {
        return () -> this.permission(
            actor.roles(), () -> {
                Roles local;
                try {
                    local = school.members().identification(actor.uid()).roles();
                } catch (final UserNotFoundException missing) {
                    local = List::of;
                }
                return local;
            }
        ).allows();
    }

    /**
     * Check a school identifier before accessing its repository entry.
     *
     * @param actor Acting account
     * @param school Requested school identifier
     * @return Global permission or permission in the requested school
     */
    default Permission permission(final UserAccount actor, final long school) {
        return new PermissionAnyOf(
            this.permission(actor), new PermissionAnyOf(
                () -> StreamSupport.stream(actor.schools().iterate().spliterator(), false)
                    .filter(target -> target.uid() == school)
                    .map(target -> this.permission(actor, target)).iterator()
            )
        );
    }

    /**
     * Evaluate account roles and inspect schools only if necessary.
     *
     * @param actor Acting account
     * @param schools Available schools
     * @return Global access or access in at least one school
     */
    default Permission permission(final UserAccount actor, final Schools schools) {
        return new PermissionAnyOf(
            List.of(
                this.permission(actor),
                new PermissionAnyOf(
                    () -> StreamSupport.stream(schools.iterate().spliterator(), false)
                        .map(school -> this.permission(actor, school)).iterator()
                )
            )
        );
    }
}
