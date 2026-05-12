package com.camppa.security;

import com.camppa.entity.Permission;
import com.camppa.entity.UserRole;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Set;

public final class RolePermissions {
    private static final EnumMap<UserRole, Set<Permission>> PERMISSIONS = new EnumMap<>(UserRole.class);

    static {
        PERMISSIONS.put(UserRole.USER, EnumSet.noneOf(Permission.class));
        PERMISSIONS.put(UserRole.STAFF, EnumSet.of(
                Permission.VIEW_OPERATIONS,
                Permission.MANAGE_BOOKINGS,
                Permission.VIEW_CUSTOMERS,
                Permission.MANAGE_SETTINGS,
                Permission.USE_CHAT,
                Permission.MANAGE_CHAT
        ));
        PERMISSIONS.put(UserRole.ADMIN, EnumSet.allOf(Permission.class));
    }

    private RolePermissions() {}

    public static Set<Permission> forRole(UserRole role) {
        if (role == null) return Set.of();
        return Set.copyOf(PERMISSIONS.getOrDefault(role, EnumSet.noneOf(Permission.class)));
    }

    public static boolean has(UserRole role, Permission permission) {
        if (role == null) return false;
        return PERMISSIONS.getOrDefault(role, EnumSet.noneOf(Permission.class)).contains(permission);
    }
}
