package de.mee02.dance.complan.registration.api;

import java.util.Optional;

public record Availability(Answer answer, Optional<String> comment) {
}
