package de.mee02.dance.complan.registration.api;

/** A value with the version it was read at. Hand the version back when saving: a changed row is a {@link ConflictException}. */
public record Versioned<T>(T value, int version) {
}
