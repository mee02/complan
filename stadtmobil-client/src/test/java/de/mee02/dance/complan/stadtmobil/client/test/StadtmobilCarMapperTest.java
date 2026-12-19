package de.mee02.dance.complan.stadtmobil.client.test;

import de.mee02.dance.complan.model.StadtmobilCar;
import de.mee02.dance.complan.stadtmobil.client.StadtmobilCarMapper;
import de.mee02.dance.complan.stadtmobil.client.entities.Bookee;
import de.mee02.dance.complan.stadtmobil.client.entities.BookeeType;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class StadtmobilCarMapperTest {
    private static final Map<String, BookeeType> TYPES = Map.of(
            "1", new BookeeType("1", "8", "c Klein"),
            "2", new BookeeType("2", "8", "d Elektro"),
            "3", new BookeeType("3", "3", "F: Kleinbus - 9 Sitze!"),
            "4", new BookeeType("4", "14", "Lastenrad"),
            "5", new BookeeType("5", "64", "C-e"));

    private static Bookee bookee(String typeId, int seats, boolean electric, boolean pool, String useMode) {
        return new Bookee("1", "8", "name", "display", pool, electric, "KA - ST 1_", seats, typeId, useMode, null, electric ? "Strom" : "Diesel");
    }

    @Test
    void combustionCar() {
        StadtmobilCar car = StadtmobilCarMapper.toCar(bookee("1", 5, false, false, "ACTIVE"), TYPES).orElseThrow();

        assertEquals(StadtmobilCar.Type.C, car.type());
        assertEquals(5, car.seats());
        assertFalse(car.electric());
        assertEquals("KA - ST 1_", car.plate());
    }

    @Test
    void electricCarGetsTheTypicalRangeOfItsClass() {
        StadtmobilCar car = StadtmobilCarMapper.toCar(bookee("2", 5, true, false, "ACTIVE"), TYPES).orElseThrow();

        assertEquals(StadtmobilCar.Type.D, car.type());
        assertTrue(car.electric());
        assertEquals(StadtmobilCar.Type.D.typicalElectricRangeKm(), car.rangeKm());
    }

    @Test
    void electricCarIsRecognisedByItsFuelTypeEvenIfTheFlagIsFalse() {
        Bookee bookee = new Bookee("1", "8", "name", "display", false, false, "KA - ST 1_", 5, "2", "ACTIVE", null, "Strom");

        assertTrue(StadtmobilCarMapper.toCar(bookee, TYPES).orElseThrow().electric());
    }

    @Test
    void uppercaseLetterWithColon() {
        assertEquals(StadtmobilCar.Type.F,
                StadtmobilCarMapper.toCar(bookee("3", 9, false, false, "ACTIVE"), TYPES).orElseThrow().type());
    }

    @Test
    void skipsEverythingThatIsNoPlainCar() {
        assertEquals(Optional.empty(), StadtmobilCarMapper.toCar(bookee("4", 1, false, false, "ACTIVE"), TYPES));
        assertEquals(Optional.empty(), StadtmobilCarMapper.toCar(bookee("5", 5, true, false, "ACTIVE"), TYPES));
        assertEquals(Optional.empty(), StadtmobilCarMapper.toCar(bookee("1", 5, false, true, "ACTIVE"), TYPES));
        assertEquals(Optional.empty(), StadtmobilCarMapper.toCar(bookee("1", 5, false, false, "INACTIVE"), TYPES));
        assertEquals(Optional.empty(), StadtmobilCarMapper.toCar(bookee("99", 5, false, false, "ACTIVE"), TYPES));
    }
}
