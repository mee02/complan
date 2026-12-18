package de.mee02.dance.complan.model;

import java.time.LocalDateTime;
import java.util.Set;

public record Competition(
        Team team,
        Set<Person> people,
        LocalDateTime startTime,
        LocalDateTime endTime
) {
}
