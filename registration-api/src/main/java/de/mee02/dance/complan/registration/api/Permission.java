package de.mee02.dance.complan.registration.api;

/**
 * What a role can allow. Roles are data in the database, permissions are code: the names are stored as text and are
 * checked by the database, so a new permission needs a migration. A person always has every right over their own data.
 */
public enum Permission {
    PROFILE_READ_BASIC,
    PROFILE_READ_DIET,
    PROFILE_READ_BIRTH_DATE,
    PROFILE_READ_LICENSE,
    PROFILE_READ_HOME,
    PROFILE_READ_CARS,
    RESPONSES_READ,
    LINEUP_EDIT,
    EVENT_LOCK,
    ROLES_MANAGE,
    PEOPLE_MANAGE,
    EVENTS_MANAGE
}
