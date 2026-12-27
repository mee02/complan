package de.mee02.dance.complan.nominatim.client.entities;

import java.math.BigDecimal;

/** One hit of Nominatim's {@code /search} (format jsonv2); the names are those of the JSON. Nominatim sends lat/lon as strings. */
public record NominatimPlace(
        String display_name,
        BigDecimal lat,
        BigDecimal lon
) {
}
