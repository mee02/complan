package de.mee02.dance.complan.nominatim.client;

import de.mee02.dance.complan.common.ConfigurationProvider;
import de.mee02.dance.complan.common.Geocoder;
import de.mee02.dance.complan.common.GeocodingException;
import de.mee02.dance.complan.nominatim.client.entities.NominatimPlace;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ServiceLoader;

/**
 * {@link Geocoder} on <a href="https://nominatim.org/">Nominatim</a>, by default the public OpenStreetMap server.
 * It follows the <a href="https://operations.osmfoundation.org/policies/nominatim/">usage policy</a> of that server:
 * <ul>
 *   <li>at most one request per second (all calls of one client share the limit),</li>
 *   <li>an application-specific {@code User-Agent},</li>
 *   <li>results are cached (the same address is never asked twice while it is in the cache),</li>
 *   <li>search on demand only: do not call it while somebody is still typing.</li>
 * </ul>
 * The data is © OpenStreetMap contributors (ODbL); show {@link #attribution()} next to the results. For more than a few
 * requests, or if addresses must not leave your servers, run your own Nominatim and set the base URL.
 *
 * <p>Settings, from the {@link ConfigurationProvider}; all optional:
 * <ul>
 *   <li>{@value #BASE_URL_KEY}, default {@value #DEFAULT_BASE_URL}</li>
 *   <li>{@value #USER_AGENT_KEY}, default {@value #DEFAULT_USER_AGENT}; for production add a contact (a URL or an
 *       e-mail address of the operator), so that OSM can reach you instead of blocking you</li>
 *   <li>{@value #COUNTRY_CODES_KEY}: comma separated ISO codes (e.g. {@code de,at,ch}) to restrict the search; default all</li>
 *   <li>{@value #MIN_INTERVAL_KEY}: milliseconds between two requests, default 1000 (do not go lower on the public server)</li>
 * </ul>
 * Addresses are personal data: they are not logged, and the cache lives in memory only.
 */
public class NominatimClient implements Geocoder {
    public static final String BASE_URL_KEY = "de.mee02.dance.complan.nominatim.client.baseUrl";
    public static final String USER_AGENT_KEY = "de.mee02.dance.complan.nominatim.client.userAgent";
    public static final String COUNTRY_CODES_KEY = "de.mee02.dance.complan.nominatim.client.countryCodes";
    public static final String MIN_INTERVAL_KEY = "de.mee02.dance.complan.nominatim.client.minIntervalMillis";
    public static final String DEFAULT_BASE_URL = "https://nominatim.openstreetmap.org/";
    public static final String DEFAULT_USER_AGENT = "complan-tournament-planner/1.0";
    public static final String ATTRIBUTION = "© OpenStreetMap contributors";

    private static final int MAX_QUERY_LENGTH = 300;
    private static final int MAX_CACHED = 500;
    private static final int LIMIT = 5;

    private final RestClient restClient;
    private final String countryCodes;
    private final long minIntervalNanos;
    private long nextRequestAt;                       // guarded by "this"
    private final Map<String, List<Result>> cache = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, List<Result>> eldest) {
            return size() > MAX_CACHED;
        }
    };

    public NominatimClient() {
        this(new Settings(ServiceLoader.load(ConfigurationProvider.class).findFirst().orElse(null)));
    }

    public NominatimClient(String baseUrl, String userAgent, String countryCodes, Duration minInterval) {
        this.countryCodes = countryCodes == null ? "" : countryCodes.strip();
        this.minIntervalNanos = minInterval.toNanos();
        this.nextRequestAt = System.nanoTime();
        JdkClientHttpRequestFactory requests = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
        requests.setReadTimeout(Duration.ofSeconds(10));
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requests)
                .defaultHeader(HttpHeaders.USER_AGENT, userAgent)
                .defaultHeader(HttpHeaders.ACCEPT_LANGUAGE, "de,en")
                .build();
    }

    private NominatimClient(Settings settings) {
        this(settings.baseUrl, settings.userAgent, settings.countryCodes, Duration.ofMillis(settings.minIntervalMillis));
    }

    private static final class Settings {
        final String baseUrl;
        final String userAgent;
        final String countryCodes;
        final long minIntervalMillis;

        Settings(ConfigurationProvider configuration) {
            baseUrl = get(configuration, BASE_URL_KEY, DEFAULT_BASE_URL);
            userAgent = get(configuration, USER_AGENT_KEY, DEFAULT_USER_AGENT);
            countryCodes = get(configuration, COUNTRY_CODES_KEY, "");
            minIntervalMillis = Long.parseLong(get(configuration, MIN_INTERVAL_KEY, "1000"));
        }

        private static String get(ConfigurationProvider configuration, String key, String fallback) {
            String value = configuration == null ? null : configuration.get(key);
            return value == null || value.isBlank() ? fallback : value.strip();
        }
    }

    @Override
    public List<Result> search(String address) {
        if (address == null || address.isBlank()) throw new IllegalArgumentException("The address is empty");
        if (address.length() > MAX_QUERY_LENGTH) throw new IllegalArgumentException("The address is too long");
        String key = address.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);

        synchronized (this) {                          // one request at a time: this is also the rate limit
            List<Result> cached = cache.get(key);
            if (cached != null) return cached;

            awaitTurn();
            List<Result> results;
            try {
                NominatimPlace[] places = restClient.get()
                        .uri(uri -> {
                            uri.path("search").queryParam("q", "{q}").queryParam("format", "jsonv2").queryParam("limit", LIMIT);
                            if (!countryCodes.isEmpty()) uri.queryParam("countrycodes", countryCodes);
                            return uri.build(key);
                        })
                        .retrieve()
                        .body(NominatimPlace[].class);
                results = places == null ? List.of() : java.util.Arrays.stream(places)
                        .filter(p -> p.lat() != null && p.lon() != null)
                        .map(p -> new Result(p.display_name(), p.lat(), p.lon()))
                        .toList();
            } catch (RuntimeException e) {
                // the message of the exception can contain the URL, and with it the address: do not pass it on
                throw new GeocodingException("The geocoding service did not answer properly (" + e.getClass().getSimpleName() + ")", null);
            }
            cache.put(key, results);
            return results;
        }
    }

    private void awaitTurn() {
        long wait = nextRequestAt - System.nanoTime();
        if (wait > 0) {
            try {
                Thread.sleep(Duration.ofNanos(wait));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new GeocodingException("Interrupted while waiting for the geocoding service", null);
            }
        }
        nextRequestAt = System.nanoTime() + minIntervalNanos;
    }

    @Override
    public String attribution() {
        return ATTRIBUTION;
    }
}
