package de.mee02.dance.complan.nominatim.client.test;

import com.sun.net.httpserver.HttpServer;
import de.mee02.dance.complan.common.Geocoder;
import de.mee02.dance.complan.common.GeocodingException;
import de.mee02.dance.complan.nominatim.client.NominatimClient;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Against a server of our own that answers like Nominatim; nothing is sent to the real one. */
public class NominatimClientTest {
    private static final String BODY = """
            [{"place_id": 1, "lat": "49.0093", "lon": "8.4044", "display_name": "Karlsruhe Teststrasse 1, Baden-Württemberg",
              "importance": 0.5, "category": "place"},
             {"place_id": 2, "lat": "48.5", "lon": "8.5", "display_name": "Second hit"}]""";

    private HttpServer server;
    private final List<String> requests = Collections.synchronizedList(new ArrayList<>());
    private final List<String> userAgents = Collections.synchronizedList(new ArrayList<>());
    private volatile int status = 200;
    private volatile String body = BODY;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            requests.add(exchange.getRequestURI().toString());
            userAgents.add(exchange.getRequestHeaders().getFirst("User-Agent"));
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private NominatimClient client(String countries, Duration interval) {
        return new NominatimClient("http://127.0.0.1:" + server.getAddress().getPort() + "/", "test-agent/1.0", countries, interval);
    }

    @Test
    void parsesTheHitsAndSendsAnIdentifyingUserAgent() {
        List<Geocoder.Result> results = client("", Duration.ZERO).search("Teststrasse 1, Karlsruhe");
        assertEquals(2, results.size());
        assertEquals("Karlsruhe Teststrasse 1, Baden-Württemberg", results.get(0).displayName());
        assertEquals(new BigDecimal("49.0093"), results.get(0).latitude());
        assertEquals(new BigDecimal("8.4044"), results.get(0).longitude());
        assertEquals(List.of("test-agent/1.0"), userAgents);
        assertEquals("/search?q=teststrasse%201%2C%20karlsruhe&format=jsonv2&limit=5", requests.get(0));   // no empty countrycodes
    }

    @Test
    void restrictsToCountriesIfConfigured() {
        client("de,at", Duration.ZERO).search("Wien");
        assertTrue(requests.get(0).contains("countrycodes=de,at") || requests.get(0).contains("countrycodes=de%2Cat"), requests.get(0));
    }

    @Test
    void theSameAddressIsAskedOnlyOnce() {
        NominatimClient client = client("", Duration.ZERO);
        var first = client.search("Teststrasse 1, Karlsruhe");
        var second = client.search("  teststrasse   1, KARLSRUHE ");
        assertEquals(first, second);
        assertEquals(1, requests.size());
        client.search("Another address");
        assertEquals(2, requests.size());
    }

    @Test
    void nothingFoundIsAnEmptyListAndAlsoCached() {
        body = "[]";
        NominatimClient client = client("", Duration.ZERO);
        assertEquals(List.of(), client.search("Nowhere"));
        assertEquals(List.of(), client.search("Nowhere"));
        assertEquals(1, requests.size());
    }

    @Test
    void requestsAreSpacedByTheMinimumInterval() {
        NominatimClient client = client("", Duration.ofMillis(300));
        long start = System.nanoTime();
        client.search("one");
        client.search("two");
        client.search("three");
        long millis = (System.nanoTime() - start) / 1_000_000;
        assertTrue(millis >= 600, "took only " + millis + " ms");
        assertEquals(3, requests.size());
    }

    @Test
    void aFailingServiceIsAnErrorThatDoesNotRevealTheAddressAndIsNotCached() {
        status = 503;
        body = "unavailable";
        NominatimClient client = client("", Duration.ZERO);
        var e = assertThrows(GeocodingException.class, () -> client.search("Secret Street 12"));
        assertFalse(e.getMessage().contains("Secret"), e.getMessage());
        status = 200;
        body = BODY;
        assertEquals(2, client.search("Secret Street 12").size());
    }

    @Test
    void garbageIsAnError() {
        body = "<html>not json</html>";
        assertThrows(GeocodingException.class, () -> client("", Duration.ZERO).search("x"));
    }

    @Test
    void blankAndHugeAddressesAreRefusedWithoutAskingAnybody() {
        NominatimClient client = client("", Duration.ZERO);
        assertThrows(IllegalArgumentException.class, () -> client.search(" "));
        assertThrows(IllegalArgumentException.class, () -> client.search(null));
        assertThrows(IllegalArgumentException.class, () -> client.search("x".repeat(301)));
        assertEquals(0, requests.size());
    }

    @Test
    void itNamesTheDataSource() {
        assertEquals("© OpenStreetMap contributors", client("", Duration.ZERO).attribution());
    }
}
