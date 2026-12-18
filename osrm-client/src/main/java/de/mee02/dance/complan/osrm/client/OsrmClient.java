package de.mee02.dance.complan.osrm.client;

import de.mee02.dance.complan.common.ConfigurationProvider;
import de.mee02.dance.complan.common.DistanceCalculator;
import de.mee02.dance.complan.osrm.client.entities.RouteResponse;
import org.apache.commons.lang3.tuple.Pair;
import org.springframework.http.HttpHeaders;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.Map;
import java.util.ServiceLoader;

public class OsrmClient implements DistanceCalculator {
    private final RestClient restClient;
    private final Map<Pair<Pair<BigDecimal, BigDecimal>, Pair<BigDecimal, BigDecimal>>, BigDecimal> knownDistances;
    private final Map<Pair<Pair<BigDecimal, BigDecimal>, Pair<BigDecimal, BigDecimal>>, BigDecimal> knownDurations;

    public OsrmClient() {
        String baseUrl = ServiceLoader.load(ConfigurationProvider.class)
                .findFirst()
                .map(conf -> conf.get("de.mee02.dance.complan.osrm.client.baseUrl"))
                .orElseGet(() -> {
                    // TODO LOG MISSING CONFIGURATION PROVIDER
                    return "https://router.project-osrm.org/";
                });

        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .defaultHeader(HttpHeaders.ACCEPT_ENCODING, "plain")
                .build();
        this.knownDistances = new HashMap<>();
        this.knownDurations = new HashMap<>();
    }

    @Override
    public BigDecimal minDistance(BigDecimal lat1, BigDecimal lon1, BigDecimal lat2, BigDecimal lon2) {
        if (this.knownDistances.containsKey(Pair.of(Pair.of(lat1, lon1), Pair.of(lat2, lon2)))) {
            return this.knownDistances.get(Pair.of(Pair.of(lat1, lon1), Pair.of(lat2, lon2)));
        }

        return update(lat1, lon1, lat2, lon2).getLeft();
    }

    @Override
    public BigDecimal minDuration(BigDecimal lat1, BigDecimal lon1, BigDecimal lat2, BigDecimal lon2) {
        if (this.knownDurations.containsKey(Pair.of(Pair.of(lat1, lon1), Pair.of(lat2, lon2)))) {
            return this.knownDurations.get(Pair.of(Pair.of(lat1, lon1), Pair.of(lat2, lon2)));
        }

        return update(lat1, lon1, lat2, lon2).getRight();
    }

    private Pair<BigDecimal, BigDecimal> update(BigDecimal lat1, BigDecimal lon1, BigDecimal lat2, BigDecimal lon2) {
        RouteResponse res = restClient.get()
                .uri("route/v1/driving/{lon1},{lat1};{lon2},{lat2}?overview=false", lon1, lat1, lon2, lat2)
                .retrieve()
                .body(RouteResponse.class);

        BigDecimal distance = switch(res.code()) {
            case OK -> res.routes().getFirst().distance().divide(BigDecimal.valueOf(1000), 2, RoundingMode.CEILING);
            case NO_ROUTE -> BigDecimal.valueOf(Double.MAX_VALUE);
            default -> throw new IllegalStateException("Unexpected value: " + res.code());
        };

        BigDecimal duration = switch(res.code()) {
            case OK -> res.routes().getFirst().duration();
            case NO_ROUTE -> BigDecimal.valueOf(Double.MAX_VALUE);
            default -> throw new IllegalStateException("Unexpected value: " + res.code());
        };

        this.knownDistances.put(Pair.of(Pair.of(lat1, lon1), Pair.of(lat2, lon2)), distance);
        this.knownDurations.put(Pair.of(Pair.of(lat1, lon1), Pair.of(lat2, lon2)), duration);

        return Pair.of(distance, duration);
    }
}
