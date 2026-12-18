package de.mee02.dance.complan.model;

import org.apache.commons.lang3.tuple.Pair;
import org.apache.commons.lang3.tuple.Triple;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public record Event(
        Location location,
        Set<Participation> participations,
        Set<Competition> competitions
) {
    public LocalDateTime startTime() {
        return competitions.stream()
                .map(Competition::startTime)
                .min(Comparator.naturalOrder())
                .orElseThrow(() -> new IllegalStateException("Event without competitions"));
    }

    public LocalDateTime endTime() {
        return competitions.stream()
                .map(Competition::endTime)
                .max(Comparator.naturalOrder())
                .orElseThrow(() -> new IllegalStateException("Event without competitions"));
    }

    public Set<Trip> availableTripsThere(Repository<StadtmobilCar> stadtmobilCarRepository) {
        var privateCars = participations.stream()
                .filter(Participation::providesCar)
                .filter(Participation::travelsThereWithTeam)
                .flatMap(p -> competitions.stream().map(c -> Pair.of(p, c)))
                .filter(p -> travelsThereAtThisCompetition(p.getLeft(), p.getRight()))
                .flatMap(p -> p.getLeft().person().ownedCars().stream().map(c -> Triple.of(p.getLeft(), p.getRight(), c)));
        var stadtmobilCars = participations.stream()
                .filter(Participation::travelsThereWithTeam)
                .flatMap(p -> competitions.stream().map(c -> Pair.of(p, c)))
                .filter(p -> travelsThereAtThisCompetition(p.getLeft(), p.getRight()))
                .flatMap(p -> stadtmobilCarRepository.getAll().stream().map(c -> Triple.of(p.getLeft(), p.getRight(), c.drivenBy(p.getLeft().person()))));
        return Stream.concat(privateCars, stadtmobilCars)
                .filter(p -> p.getRight().mayBeDrivenBy(p.getLeft().person(), p.getMiddle().startTime().toLocalDate()))
                .map(p -> new Trip(
                        p.getMiddle().startTime().toLocalDate(),
                        p.getLeft().comingFrom(),
                        List.of(),
                        location,
                        p.getRight(),
                        Set.of(p.getLeft().person())))
                .collect(Collectors.toSet());
    }

    public Set<Location> requiredViasThere(LocalDate date) {
        return participations.stream()
                .filter(p -> !p.comingFrom().equals(Location.SUEDWERK_KARLSRUHE))
                .filter(Participation::travelsThereWithTeam)
                .filter(p -> !p.providesCar())
                .filter(p -> competitions.stream()
                        .filter(c -> travelsThereAtThisCompetition(p, c))
                        .anyMatch(c -> c.startTime().toLocalDate().equals(date)))
                .map(Participation::comingFrom)
                .collect(Collectors.toSet());
    }

    public LocalDateTime earliestStartAt(LocalDate date) {
        return competitions.stream()
                .map(Competition::startTime)
                .filter(t -> t.toLocalDate().equals(date))
                .min(Comparator.naturalOrder())
                .orElseThrow();
    }

    public Set<Trip> availableTripsBack(Repository<StadtmobilCar> stadtmobilCarRepository) {
        var privateCars = participations.stream()
                .filter(Participation::providesCar)
                .filter(Participation::travelsBackWithTeam)
                .flatMap(p -> competitions.stream().map(c -> Pair.of(p, c)))
                .filter(p -> travelsBackAtThisCompetition(p.getLeft(), p.getRight()))
                .flatMap(p -> p.getLeft().person().ownedCars().stream().map(c -> Triple.of(p.getLeft(), p.getRight(), c)));
        var stadtmobilCars = participations.stream()
                .filter(Participation::travelsBackWithTeam)
                .flatMap(p -> competitions.stream().map(c -> Pair.of(p, c)))
                .filter(p -> travelsBackAtThisCompetition(p.getLeft(), p.getRight()))
                .flatMap(p -> stadtmobilCarRepository.getAll().stream().map(c -> Triple.of(p.getLeft(), p.getRight(), c.drivenBy(p.getLeft().person()))));
        return Stream.concat(privateCars, stadtmobilCars)
                .filter(p -> p.getRight().mayBeDrivenBy(p.getLeft().person(), p.getMiddle().endTime().toLocalDate()))
                .map(p -> new Trip(
                        p.getMiddle().endTime().toLocalDate(),
                        location,
                        List.of(),
                        p.getLeft().goingTo(),
                        p.getRight(),
                        Set.of(p.getLeft().person())))
                .collect(Collectors.toSet());
    }

    public Set<Location> requiredViasBack(LocalDate date) {
        return participations.stream()
                .filter(p -> !p.goingTo().equals(Location.SUEDWERK_KARLSRUHE))
                .filter(Participation::travelsBackWithTeam)
                .filter(p -> !p.providesCar())
                .filter(p -> competitions.stream()
                        .filter(c -> travelsBackAtThisCompetition(p, c))
                        .anyMatch(c -> c.endTime().toLocalDate().equals(date)))
                .map(Participation::goingTo)
                .collect(Collectors.toSet());
    }

    public LocalDateTime latestEndAt(LocalDate date) {
        return competitions.stream()
                .map(Competition::endTime)
                .filter(t -> t.toLocalDate().equals(date))
                .max(Comparator.naturalOrder())
                .orElseThrow();
    }

    public Set<HotelStay> necessaryHotelStays(Location hotel) {
        Map<Person, List<Competition>> competitionsByPerson =
                competitions.stream()
                        .flatMap(c -> c.people().stream()
                                .map(p -> Map.entry(p, c)))
                        .collect(Collectors.groupingBy(
                                Map.Entry::getKey,
                                Collectors.mapping(Map.Entry::getValue, Collectors.toList())
                        ));

        return participations.stream()
                .filter(Participation::staysOvernight)
                .filter(Participation::needsHotelForOvernight)
                .map(p -> {
                    List<Competition> comps = competitionsByPerson.get(p.person());

                    LocalDate start = comps.stream()
                            .map(c -> c.startTime().toLocalDate())
                            .min(LocalDate::compareTo)
                            .orElse(LocalDate.now());

                    LocalDate end = comps.stream()
                            .map(c -> c.endTime().toLocalDate())
                            .max(LocalDate::compareTo)
                            .orElse(LocalDate.now());

                    return new HotelStay(p.person(), hotel, start, end);
                })
                .filter(stay -> !stay.start().equals(stay.end()))
                .collect(Collectors.toSet());
    }

    public Set<Person> peopleTravellingThereWithTeamAt(LocalDate date) {
        Set<Person> peopleTravelling = new HashSet<>();

        for (Participation participation : participations) {
            for (Competition competition : competitions) {
                if (competition.startTime().toLocalDate().equals(date) &&
                        participation.travelsThereWithTeam() &&
                        travelsThereAtThisCompetition(participation, competition)) {
                    peopleTravelling.add(participation.person());
                }
            }
        }

        return peopleTravelling;
    }

    public Set<Person> peopleTravellingBackWithTeamAt(LocalDate date) {
        Set<Person> peopleTravelling = new HashSet<>();

        for (Participation participation : participations) {
            for (Competition competition : competitions) {
                if (competition.endTime().toLocalDate().equals(date) &&
                        participation.travelsBackWithTeam() &&
                        travelsBackAtThisCompetition(participation, competition)) {
                    peopleTravelling.add(participation.person());
                }
            }
        }

        return peopleTravelling;
    }

    private boolean travelsThereAtThisCompetition(Participation participation, Competition competition) {
        return competition.people().contains(participation.person()) &&
                competitions.stream()
                        .filter(c -> c.startTime().isBefore(competition.startTime()))
                        .max(Comparator.comparing(Competition::startTime))
                        .map(c -> !c.people().contains(participation.person()) || !participation.staysOvernight())
                        .orElse(true);
    }

    private boolean travelsBackAtThisCompetition(Participation participation, Competition competition) {
        return competition.people().contains(participation.person()) &&
                competitions.stream()
                        .filter(c -> c.startTime().isAfter(competition.startTime()))
                        .min(Comparator.comparing(Competition::startTime))
                        .map(c -> !c.people().contains(participation.person()) || !participation.staysOvernight())
                        .orElse(true);
    }
}
