/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

/**
 * Role assignment exception.
 *
 * @since 0.0.1
 */
public final class RoleAssignmentException extends Exception {

    /**
     * New exception.
     *
     * @param message Error message
     */
    public RoleAssignmentException(final String message) {
        this(message, null);
    }

    /**
     * Invalid role input with its original failure.
     *
     * @param message Error message
     * @param cause Parsing failure
     */
    public RoleAssignmentException(final String message, final Throwable cause) {
        super(message, cause);
    }
}
