package de.mee02.dance.complan.model;

import java.time.Instant;
import java.util.List;

/**
 * Finds real Stadtmobil cars for a planned one. The template is a partially initialised car (class, seats, drive
 * type); the results are fully initialised cars of the same kind (e.g. with their plate).
 */
public interface CarFinder {
    /**
     * @return cars matching the template that are free for the whole time window, best match for the person first
     * (nearest to their home); empty if the person has no home location, so no car is proposed for them
     */
    List<StadtmobilCar> find(StadtmobilCar template, Person person, Instant start, Instant end);
}
