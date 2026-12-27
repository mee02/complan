package de.mee02.dance.complan.common;

import java.math.BigDecimal;
import java.util.List;

/**
 * Turns a free-text address into positions. Implementations are plugged in through the {@link java.util.ServiceLoader},
 * like the {@link DistanceCalculator}. An address is personal data: it is sent to whatever service the implementation uses.
 */
public interface Geocoder {
    /** A position with the name the service knows it by. */
    record Result(String displayName, BigDecimal latitude, BigDecimal longitude) {
    }

    /**
     * @return the best matches, best first; empty if nothing was found
     * @throws IllegalArgumentException for a blank or very long address
     * @throws GeocodingException       if the service cannot be asked or does not answer properly
     */
    List<Result> search(String address);

    /** What has to be shown next to the results (the licence of the data), possibly empty. */
    default String attribution() {
        return "";
    }
}
