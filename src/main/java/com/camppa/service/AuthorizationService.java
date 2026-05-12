package com.camppa.service;

import com.camppa.entity.Permission;
import com.camppa.entity.User;
import com.camppa.security.RolePermissions;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.Set;

@Service
public class AuthorizationService {
    private final UserService userService;

    public AuthorizationService(UserService userService) {
        this.userService = userService;
    }

    public Optional<User> require(String authorizationHeader, Permission permission) {
        return userService.validateToken(authorizationHeader)
                .filter(user -> RolePermissions.has(user.getRole(), permission));
    }

    public Set<Permission> permissionsFor(User user) {
        return RolePermissions.forRole(user.getRole());
    }
}
