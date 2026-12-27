package de.mee02.dance.complan.model;

/**
 * Where the data to plan with comes from. Implementations are plugged in through the {@link java.util.ServiceLoader},
 * like the {@code DistanceCalculator}.
 */
public interface PlanningRepository {
    /**
     * The event with this (unique) name, with its competitions, the people and their cars, and how everybody takes part.
     *
     * @throws IllegalArgumentException if there is no such event
     */
    Event loadEvent(String name);

    /** Templates of the Stadtmobil cars the planner may rent (partially initialised cars without a driver). */
    Repository<StadtmobilCar> stadtmobilTemplates();
}
