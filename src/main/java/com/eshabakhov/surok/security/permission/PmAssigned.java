/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.security.permission;

import com.eshabakhov.surok.School;
import com.eshabakhov.surok.UrAccount;
import com.eshabakhov.surok.User;
import com.eshabakhov.surok.user.Roles;
import com.eshabakhov.surok.user.UserNotFoundException;
import java.util.Set;
import java.util.function.BooleanSupplier;

/**
 * Permission granted by any expected role among current scoped assignments.
 * For example, a director's role applies only within the supplied school.
 *
 * @since 0.0.1
 */
public final class PmAssigned implements Permission {

    /** Evaluation using current assignments. */
    private final BooleanSupplier check;

    /**
     * New permission without a school context.
     *
     * @param actor Acting visitor
     * @param expected Permitted roles
     */
    public PmAssigned(final User actor, final Set<Roles.RoleEnum> expected) {
        this(
            () -> expected.stream().filter(
                role -> role == Roles.RoleEnum.ADMIN || role == Roles.RoleEnum.ANONYMOUS
            ).anyMatch(actor.roles()::contains)
        );
    }

    /**
     * New permission with account and target-school roles.
     *
     * @param actor Acting account
     * @param school Target school
     * @param expected Permitted roles
     */
    public PmAssigned(
        final UrAccount actor, final School school, final Set<Roles.RoleEnum> expected
    ) {
        this(
            () -> {
                boolean allowed = expected.contains(Roles.RoleEnum.ADMIN)
                    && actor.roles().contains(Roles.RoleEnum.ADMIN);
                if (!allowed) {
                    try {
                        allowed = expected.stream().anyMatch(
                            school.members().identification(actor.uid()).roles()::contains
                        );
                    } catch (final UserNotFoundException missing) {
                        allowed = false;
                    }
                }
                return allowed;
            }
        );
    }

    /**
     * New permission evaluated on demand.
     *
     * @param check Assignment check
     */
    private PmAssigned(final BooleanSupplier check) {
        this.check = check;
    }

    @Override
    public boolean allows() {
        return this.check.getAsBoolean();
    }
}
