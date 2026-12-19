package de.mee02.dance.complan.stadtmobil.client;

import de.mee02.dance.complan.model.StadtmobilCar;
import de.mee02.dance.complan.stadtmobil.client.entities.Bookee;
import de.mee02.dance.complan.stadtmobil.client.entities.BookeeType;

import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Turns an API vehicle into a {@link StadtmobilCar}. The class comes from the vehicle type name, which starts with
 * the class letter ("d Elektro", "D: Van"). The API does not publish the "Buchbar ab" rules, so every car gets the
 * standard {@code DriverRequirement}; the electric range is the typical one of the class.
 */
public final class StadtmobilCarMapper {
    private static final Pattern CLASS_LETTER = Pattern.compile("^\\s*([A-Ha-h])(?:\\s|:|$)");

    private StadtmobilCarMapper() {
    }

    /** {@code isElectroMobile} is false for the electric cars of this fleet; the fuel type "Strom" is reliable. */
    private static boolean isElectric(Bookee bookee) {
        return bookee.isElectroMobile() || "Strom".equals(bookee.fuelTypeName());
    }

    /** Empty for pool entries, inactive vehicles, and vehicles that are no car of class A to H (bikes, trailers...). */
    public static Optional<StadtmobilCar> toCar(Bookee bookee, Map<String, BookeeType> types) {
        if (bookee.isPool() || !"ACTIVE".equals(bookee.useMode()) || bookee.seatCount() <= 0) return Optional.empty();

        BookeeType bookeeType = types.get(bookee.bookeeTypeId());
        if (bookeeType == null) return Optional.empty();

        Matcher matcher = CLASS_LETTER.matcher(bookeeType.name());
        if (!matcher.find()) return Optional.empty();

        StadtmobilCar.Type type = StadtmobilCar.Type.valueOf(matcher.group(1).toUpperCase());
        String plate = bookee.licenseNumber() == null ? bookee.name() : bookee.licenseNumber().trim();

        return Optional.of(isElectric(bookee)
                ? StadtmobilCar.electric(bookee.seatCount(), type, plate)
                : new StadtmobilCar(bookee.seatCount(), type, plate));
    }
}
