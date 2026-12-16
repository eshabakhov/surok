/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import com.eshabakhov.surok.error.SimpleError;
import com.eshabakhov.surok.media.MdJson;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

/**
 * User exception handler for controllers.
 *
 * <p>This class provides centralized exception handling for all controllers
 * in user's package.</p>
 *
 * @since 0.0.1
 */
@ControllerAdvice(basePackages = "com.eshabakhov.surok.user")
public final class UserExceptionHandler {

    /**
     * New user exception handler.
     */
    public UserExceptionHandler() {
        // Intentionally empty.
    }

    /**
     * Return the original role error even when it is nested in a transaction failure.
     *
     * @param exception Assignment failure
     * @return Error response
     */
    @ExceptionHandler(RoleAssignmentException.class)
    public ResponseEntity<Object> handleRoleAssignment(final RoleAssignmentException exception) {
        return this.badRequest(exception);
    }

    /**
     * Format an invalid user request as a JSON error.
     *
     * @param exception Failure
     * @return Error response
     * @checkstyle NonStaticMethodCheck (2 lines)
     */
    @ExceptionHandler(
        {
            RegistrationException.class,
            UserCreationException.class
        }
    )
    public ResponseEntity<Object> badRequest(final Exception exception) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .contentType(MediaType.APPLICATION_JSON).body(
                new SimpleError(exception.getMessage()).print(new MdJson()).print()
            );
    }
}
