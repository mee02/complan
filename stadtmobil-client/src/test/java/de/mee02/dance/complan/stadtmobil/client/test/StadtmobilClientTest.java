package de.mee02.dance.complan.stadtmobil.client.test;

import de.mee02.dance.complan.model.CarFinder;
import de.mee02.dance.complan.model.Person;
import de.mee02.dance.complan.model.StadtmobilCar;
import de.mee02.dance.complan.stadtmobil.client.StadtmobilClient;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ServiceLoader;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class StadtmobilClientTest {
    @Test
    void isProvidedThroughTheServiceLoader() {
        assertInstanceOf(StadtmobilClient.class, ServiceLoader.load(CarFinder.class).findFirst().orElseThrow());
    }

    @Test
    void personWithoutHomeGetsNoCarsAndNoRequestIsSent() {
        Person nowhere = new Person("P", Set.of(), LocalDate.of(2000, 1, 1), LocalDate.of(2018, 1, 1),
                StadtmobilCar.Type.H, 9);

        assertTrue(new StadtmobilClient()
                .find(new StadtmobilCar(5, StadtmobilCar.Type.D), nowhere, Instant.now(), Instant.now()).isEmpty());
    }
}
