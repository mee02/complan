package de.mee02.dance.complan.registration.api;

import java.util.Set;

public record Role(RoleId id, String name, Set<Permission> permissions) {
}
