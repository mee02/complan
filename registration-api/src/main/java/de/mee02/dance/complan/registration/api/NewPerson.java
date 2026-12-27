package de.mee02.dance.complan.registration.api;

import java.time.LocalDate;

/** What it takes to add a person; everything else they enter themselves. {@code shortName}: one to four letters or digits. */
public record NewPerson(String shortName, String firstName, String lastName, LocalDate birthDate) {
}
