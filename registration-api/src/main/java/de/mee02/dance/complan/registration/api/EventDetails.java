package de.mee02.dance.complan.registration.api;

/** What is entered for an event; the venue is a free address with the position the backend geocoded for it. */
public record EventDetails(String name, Place venue) {
}
