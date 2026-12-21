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
final class RolesPositions implements Roles {

    /** Available school positions. */
    private final List<Role> positions = List.of(
        new RoleNamed(RoleEnum.DIRECTOR), new RoleNamed(RoleEnum.DEPUTY_DIRECTOR),
        new RoleNamed(RoleEnum.TEACHER), new RoleNamed(RoleEnum.STUDENT)
    );

    @Override
    public List<Role> list() {
        return this.positions;
    }
}
