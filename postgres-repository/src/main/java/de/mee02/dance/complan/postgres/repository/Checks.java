package de.mee02.dance.complan.postgres.repository;

import de.mee02.dance.complan.registration.api.Place;
import de.mee02.dance.complan.registration.api.ValidationException;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Validation that gives the form a field name, before a constraint of the database would only give a message. */
final class Checks {
    static final int MAX_TEXT = 1000;

    private Checks() {
    }

    static String text(String field, String value, boolean required) {
        if (value == null || value.isBlank()) {
            if (required) throw new ValidationException(field, "must not be empty");
            return null;
        }
        if (value.length() > MAX_TEXT) throw new ValidationException(field, "is too long");
        return value.strip();
    }

    static void require(boolean ok, String field, String message) {
        if (!ok) throw new ValidationException(field, message);
    }

    /** The place with its coordinates rounded to what the database stores. */
    static Place place(String field, Place place) {
        String address = text(field + ".address", place.address(), true);
        Checks.require(place.latitude() != null && place.longitude() != null, field, "needs coordinates");
        BigDecimal lat = place.latitude().setScale(5, RoundingMode.HALF_UP);
        BigDecimal lng = place.longitude().setScale(5, RoundingMode.HALF_UP);
        Checks.require(lat.abs().compareTo(BigDecimal.valueOf(90)) <= 0, field + ".latitude", "must be between -90 and 90");
        Checks.require(lng.abs().compareTo(BigDecimal.valueOf(180)) <= 0, field + ".longitude", "must be between -180 and 180");
        return new Place(address, lat, lng);
    }
}
