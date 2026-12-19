package de.mee02.dance.complan.stadtmobil.client.entities;

/** A vehicle that is free in the requested time window, as returned by {@code /bookingproposals}. */
public record BookingProposal(String id, String bookeeId, int availabilitySize) {
}
