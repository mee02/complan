package de.mee02.dance.complan.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public record Trip(
        LocalDate date,
        Location from,
        List<Location> vias,
        Location to,
        Car car,
        Set<Person> passengers
) {
    public static Trip merge(Trip a, Trip b) {
        List<Location> vias = new ArrayList<>(a.vias.size() + b.vias.size() + 1);
        vias.addAll(a.vias);
        vias.add(a.to);
        vias.addAll(b.vias);
        return new Trip(
                a.date,
                a.from,
                vias,
                b.to,
                b.car(),
                b.passengers()
        );
    }

    public Trip withVias(List<Location> vias) {
        return new Trip(date, from, vias, to, car, passengers);
    }
}
