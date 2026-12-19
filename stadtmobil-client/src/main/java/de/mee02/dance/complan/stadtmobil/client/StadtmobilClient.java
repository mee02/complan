package de.mee02.dance.complan.stadtmobil.client;

import de.mee02.dance.complan.common.ConfigurationProvider;
import de.mee02.dance.complan.model.CarFinder;
import de.mee02.dance.complan.model.Person;
import de.mee02.dance.complan.model.StadtmobilCar;
import de.mee02.dance.complan.stadtmobil.client.entities.Bookee;
import de.mee02.dance.complan.stadtmobil.client.entities.BookeeType;
import de.mee02.dance.complan.stadtmobil.client.entities.BookingProposal;
import de.mee02.dance.complan.stadtmobil.client.entities.Place;
import org.springframework.http.HttpHeaders;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.ServiceLoader;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Finds real Stadtmobil cars through the booking API of the Stadtmobil web app. It is provided as a
 * {@link CarFinder} through the {@link ServiceLoader}. Settings are read from the {@link ConfigurationProvider}:
 * <ul>
 *   <li>{@value #BASE_URL_KEY} (default {@value #DEFAULT_BASE_URL}),</li>
 *   <li>{@value #API_KEY_KEY} (default {@link #DEFAULT_API_KEY}),</li>
 *   <li>{@value #RANGE_KEY}: first search radius around the home of the person in meters (default
 *       {@value #DEFAULT_RANGE_METERS}),</li>
 *   <li>{@value #MAX_RANGE_KEY}: the radius is doubled as long as no car is found, up to this limit (default
 *       {@value #DEFAULT_MAX_RANGE_METERS}).</li>
 * </ul>
 */
public class StadtmobilClient implements CarFinder {
    public static final String BASE_URL_KEY = "de.mee02.dance.complan.stadtmobil.client.baseUrl";
    public static final String API_KEY_KEY = "de.mee02.dance.complan.stadtmobil.client.apiKey";
    public static final String RANGE_KEY = "de.mee02.dance.complan.stadtmobil.client.rangeMeters";
    public static final String MAX_RANGE_KEY = "de.mee02.dance.complan.stadtmobil.client.maxRangeMeters";

    public static final String DEFAULT_BASE_URL = "https://de1.cantamen.de/casirest/v3";
    /** The key the public Stadtmobil web app sends to every visitor; used if no key is configured. */
    public static final String DEFAULT_API_KEY = "13b4f89e-64e5-1451-f8df-76a79726da10";
    public static final int DEFAULT_RANGE_METERS = 1_500;
    public static final int DEFAULT_MAX_RANGE_METERS = 6_000;

    private final RestClient restClient;
    private final int rangeMeters;
    private final int maxRangeMeters;

    public StadtmobilClient() {
        ConfigurationProvider configuration = ServiceLoader.load(ConfigurationProvider.class).findFirst().orElse(null);
        String baseUrl = setting(configuration, BASE_URL_KEY, DEFAULT_BASE_URL);
        String apiKey = setting(configuration, API_KEY_KEY, DEFAULT_API_KEY);
        this.rangeMeters = Integer.parseInt(setting(configuration, RANGE_KEY, String.valueOf(DEFAULT_RANGE_METERS)));
        this.maxRangeMeters = Integer.parseInt(setting(configuration, MAX_RANGE_KEY, String.valueOf(DEFAULT_MAX_RANGE_METERS)));

        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .defaultHeader(HttpHeaders.ACCEPT_ENCODING, "identity")
                .defaultHeader(HttpHeaders.ORIGIN, "https://mein.stadtmobil.de")
                .defaultHeader(HttpHeaders.REFERER, "https://mein.stadtmobil.de/")
                .defaultHeader("X-API-Key", apiKey)
                .build();
    }

    private static String setting(ConfigurationProvider configuration, String key, String defaultValue) {
        // TODO LOG MISSING CONFIGURATION PROVIDER
        String value = configuration == null ? null : configuration.get(key);
        return value == null || value.isBlank() ? defaultValue : value;
    }

    /**
     * Real cars of the same class, seats and drive type as the template that are free for the whole time window, the
     * nearest station to the person's home first. The search starts close to the home and widens (doubling the radius)
     * while nothing is found. Only the coordinates of the home are sent to the API.
     */
    @Override
    public List<StadtmobilCar> find(StadtmobilCar template, Person person, Instant start, Instant end) {
        if (person.home().isEmpty()) return List.of();
        BigDecimal latitude = person.home().get().latitude();
        BigDecimal longitude = person.home().get().longitude();

        Map<String, BookeeType> types = Arrays.stream(restClient.get().uri("/bookeetypes").retrieve()
                        .body(BookeeType[].class))
                .collect(Collectors.toMap(BookeeType::id, Function.identity()));

        int range = Math.min(rangeMeters, maxRangeMeters);
        while (true) {
            List<StadtmobilCar> cars = findNear(template, types, latitude, longitude, range, start, end);
            if (!cars.isEmpty() || range >= maxRangeMeters) return cars;
            range = Math.min(range * 2, maxRangeMeters);
        }
    }

    private List<StadtmobilCar> findNear(StadtmobilCar template, Map<String, BookeeType> types,
                                         BigDecimal latitude, BigDecimal longitude, int rangeMeters,
                                         Instant start, Instant end) {

        Set<String> freeIds = Arrays.stream(restClient.get()
                        .uri(uri -> uri.path("/bookingproposals")
                                .queryParam("expand", "bookeeId")
                                .queryParam("lat", latitude)
                                .queryParam("lng", longitude)
                                .queryParam("range", rangeMeters)
                                .queryParam("start", start)
                                .queryParam("end", end)
                                .build())
                        .retrieve()
                        .body(BookingProposal[].class))
                .map(BookingProposal::bookeeId)
                .collect(Collectors.toSet());

        Bookee[] bookees = restClient.get()
                .uri(uri -> uri.path("/bookees")
                        .queryParam("expand", "bookeeTypeId")
                        .queryParam("expand", "place")
                        .queryParam("lat", latitude)
                        .queryParam("lng", longitude)
                        .queryParam("range", rangeMeters)
                        .build())
                .retrieve()
                .body(Bookee[].class);

        record Match(StadtmobilCar car, double distanceKm) {
        }

        List<Match> matches = new ArrayList<>();
        for (Bookee bookee : bookees) {
            if (!freeIds.contains(bookee.id()) || bookee.place() == null || bookee.place().geoCoordinate() == null) {
                continue;
            }
            StadtmobilCar car = StadtmobilCarMapper.toCar(bookee, types).orElse(null);
            if (car == null || car.type() != template.type() || car.seats() != template.seats()
                    || car.electric() != template.electric()) {
                continue;
            }
            Place.GeoCoordinate station = bookee.place().geoCoordinate();
            matches.add(new Match(car, haversineKm(latitude.doubleValue(), longitude.doubleValue(),
                    station.latitude().doubleValue(), station.longitude().doubleValue())));
        }
        return matches.stream().sorted(Comparator.comparingDouble(Match::distanceKm)).map(Match::car).toList();
    }

    private static double haversineKm(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double h = Math.pow(Math.sin(dLat / 2), 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.pow(Math.sin(dLng / 2), 2);
        return 2 * 6371.0 * Math.asin(Math.sqrt(h));
    }
}
