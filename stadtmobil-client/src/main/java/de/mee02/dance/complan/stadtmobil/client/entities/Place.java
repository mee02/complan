package de.mee02.dance.complan.stadtmobil.client.entities;

import java.math.BigDecimal;

/** A Stadtmobil station; returned inside a vehicle when requested with {@code expand=place}. */
public record Place(String id, String name, GeoCoordinate geoCoordinate, Address address) {
    public record GeoCoordinate(BigDecimal latitude, BigDecimal longitude) {
    }

    public record Address(String street, String streetNr, String postalCode, String city) {
    }
}
