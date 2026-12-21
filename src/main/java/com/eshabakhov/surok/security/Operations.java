/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.security;

import com.eshabakhov.surok.Printable;
import com.eshabakhov.surok.School;
import com.eshabakhov.surok.UserAccount;
import java.util.stream.StreamSupport;
import org.springframework.web.bind.annotation.RequestMethod;

/**
 * Operations available in an API catalog.
 * For example, resolve Buildings.create independently of its controller and URL.
 *
 * @since 0.0.1
 */
public interface Operations extends Printable {

    /**
     * Enumerate described operations.
     *
     * @return Operations in declaration order
     */
    Iterable<Operation> iterate();

    /**
     * Authorize an account using its current global assignments.
     *
     * @param identifier Declared operation
     * @param actor Current account
     * @return Authorized account
     */
    default UserAccount permit(final String identifier, final UserAccount actor) {
        return this.operation(identifier).permission(actor).permit(actor);
    }

    /**
     * Authorize an account in the requested school.
     *
     * @param identifier Declared operation
     * @param actor Current account
     * @param school Target school
     * @return Authorized account
     */
    default UserAccount permit(
        final String identifier, final UserAccount actor, final School school
    ) {
        return this.operation(identifier).permission(actor, school).permit(actor);
    }

    /**
     * Find an operation by its identifier.
     *
     * @param identifier Declared identifier
     * @return Described operation
     */
    default Operation operation(final String identifier) {
        return StreamSupport.stream(this.iterate().spliterator(), false)
            .filter(operation -> identifier.equals(operation.identifier())).findFirst().orElseThrow(
                () -> new IllegalArgumentException(
                    String.format("Unknown API operation: %s", identifier)
                )
            );
    }

    /**
     * Find an operation by its HTTP binding.
     *
     * @param path Path template
     * @param method HTTP method
     * @return Described operation
     */
    default Operation operation(final String path, final RequestMethod method) {
        return StreamSupport.stream(this.iterate().spliterator(), false).filter(
            operation -> path.equals(operation.path()) && method == operation.method()
        ).findFirst().orElseThrow(
            () -> new IllegalArgumentException(
                String.format("Unknown API operation: %s %s", method, path)
            )
        );
    }
}
