package de.mee02.dance.complan.registration.api;

import java.math.BigDecimal;

/** A free-text address with the coordinates the backend geocoded for it; the repository never geocodes. */
public record Place(String address, BigDecimal latitude, BigDecimal longitude) {
}
