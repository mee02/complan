package de.mee02.dance.complan.stadtmobil.client.entities;

/** A vehicle type as returned by {@code /bookeetypes}, e.g. "d Elektro" or "D: Van". */
public record BookeeType(String id, String provId, String name) {
}
