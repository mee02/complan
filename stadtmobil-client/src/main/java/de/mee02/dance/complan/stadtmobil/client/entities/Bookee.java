package de.mee02.dance.complan.stadtmobil.client.entities;

/** A bookable vehicle as returned by {@code /bookees}; only the fields we use. */
public record Bookee(
        String id,
        String provId,
        String name,
        String displayName,
        boolean isPool,
        boolean isElectroMobile,
        String licenseNumber,
        int seatCount,
        String bookeeTypeId,
        String useMode,
        Place place,
        String fuelTypeName
) {
}
