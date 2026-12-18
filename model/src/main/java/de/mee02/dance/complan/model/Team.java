package de.mee02.dance.complan.model;

import java.util.Set;

public record Team(
        char identifier,
        Set<Person> dancers,
        Set<Person> coaches
) {
}
