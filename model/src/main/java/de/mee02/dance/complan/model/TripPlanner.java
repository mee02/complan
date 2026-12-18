package de.mee02.dance.complan.model;

import java.util.Set;

public interface TripPlanner {
    Set<Trip> calculateTrips(Event event, Repository<StadtmobilCar> stadtmobilCarRepository);
}
