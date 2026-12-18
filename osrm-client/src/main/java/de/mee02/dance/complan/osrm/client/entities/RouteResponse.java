package de.mee02.dance.complan.osrm.client.entities;

import java.util.List;

public record RouteResponse(
    Code code,
    List<Route> routes
) {
}
