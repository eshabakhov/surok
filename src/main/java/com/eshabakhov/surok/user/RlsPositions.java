/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import java.util.List;

/**
 * Roles available for assignment in a school.
 *
 * @since 0.0.1
 */
final class RlsPositions implements Roles {

    /** Available school positions. */
    private final List<Role> positions = List.of(
        new RlNamed(RoleEnum.DIRECTOR), new RlNamed(RoleEnum.DEPUTY_DIRECTOR),
        new RlNamed(RoleEnum.TEACHER), new RlNamed(RoleEnum.STUDENT)
    );

    @Override
    public boolean contains(final RoleEnum role) {
        return this.positions.stream().anyMatch(position -> role.name().equals(position.name()));
    }

    @Override
    public List<Role> list() {
        return this.positions;
    }
}
