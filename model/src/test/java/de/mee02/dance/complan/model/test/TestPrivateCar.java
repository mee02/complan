package de.mee02.dance.complan.model.test;

import de.mee02.dance.complan.model.Person;
import de.mee02.dance.complan.model.PrivateCar;
import de.mee02.dance.complan.model.StadtmobilCar;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class TestPrivateCar {
    private static final Person OWNER = new Person("P", Set.of(), LocalDate.of(2000, 1, 1),
            LocalDate.of(2018, 1, 1), StadtmobilCar.Type.H, 5);

    @Test
    void combustionCarsDriveAnyDistance() {
        PrivateCar car = new PrivateCar(OWNER, 4);
        assertFalse(car.electric());
        assertTrue(car.canDrive(BigDecimal.valueOf(5000)));
        assertEquals(1, car.priority());
    }

    @Test
    void electricCarsDriveOnlyWithinTheirRange() {
        PrivateCar car = PrivateCar.electric(OWNER, 4, 200);
        assertTrue(car.electric());
        assertTrue(car.canDrive(BigDecimal.valueOf(200)));
        assertFalse(car.canDrive(new BigDecimal("200.1")));
    }

    @Test
    void priorityAndRangeArePartOfTheCar() {
        PrivateCar car = new PrivateCar(OWNER, 4);
        assertNotEquals(car, car.withPriority(2));
        assertNotEquals(car, PrivateCar.electric(OWNER, 4, 200));
        assertEquals(car, new PrivateCar(OWNER, 4).withPriority(1));
    }
}
