package de.mee02.dance.complan.model;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.PriorityQueue;
import java.util.Set;

public record StadtmobilCar(
        int seats,
        Type type,
        boolean electric,
        String plate,
        Person driver,
        int rangeKm,
        DriverRequirement requirement
) implements Car {
    private static final BigDecimal BASIC_COSTS = BigDecimal.valueOf(120, 2);

    public StadtmobilCar(int seats, Type type) {
        this(seats, type, false, "", null, 0, DriverRequirement.STANDARD);
    }

    public StadtmobilCar(int seats, Type type, String plate) {
        this(seats, type, false, plate, null, 0, DriverRequirement.STANDARD);
    }

    public StadtmobilCar(int seats, Type type, String plate, Person driver) {
        this(seats, type, false, plate, driver, 0, DriverRequirement.STANDARD);
    }

    /**
     * An electric car; it has the time tariff of its class, but 3 ct less per km. Its usable range is the typical
     * one of its class (see {@link Type#typicalElectricRangeKm()}).
     */
    public static StadtmobilCar electric(int seats, Type type, String plate) {
        return electric(seats, type, plate, type.typicalElectricRangeKm());
    }

    /** @param rangeKm distance the car can reliably drive on a full battery, keeping the 25 % reserve (motorway, winter) */
    public static StadtmobilCar electric(int seats, Type type, String plate, int rangeKm) {
        return new StadtmobilCar(seats, type, true, plate, null, rangeKm, DriverRequirement.STANDARD);
    }

    public StadtmobilCar drivenBy(Person driver) {
        return new StadtmobilCar(seats, type, electric, plate, driver, rangeKm, requirement);
    }

    /** The same car with the booking requirement of its model ("Buchbar ab" of the fleet page). */
    public StadtmobilCar requiring(DriverRequirement requirement) {
        return new StadtmobilCar(seats, type, electric, plate, driver, rangeKm, requirement);
    }

    /**
     * The booking requirement of this car's model ("Buchbar ab" of the fleet page). It differs per model, not per
     * class: e.g. the VW ID.3 (class E) has none, the Cupra Formentor (class E) needs 25 years plus 2 years of
     * licence, the 9 seaters need 2 years of licence. Models without an entry have no restriction.
     */
    @Override
    public DriverRequirement driverRequirement() {
        return requirement;
    }

    /** Licence and age rules plus the driver's own comfort limit for the size of the car. */
    @Override
    public boolean mayBeDrivenBy(Person person, java.time.LocalDate date) {
        return Car.super.mayBeDrivenBy(person, date) && person.isComfortableWith(type, seats);
    }

    /** How many times the car has to be charged on its way when driving this distance (0 if it is not electric). */
    public int chargingStops(java.math.BigDecimal distanceKm) {
        if (!electric || rangeKm <= 0) return 0;
        return Math.max(0, distanceKm.divide(BigDecimal.valueOf(rangeKm), 0, RoundingMode.CEILING).intValue() - 1);
    }

    @Override
    public BigDecimal costs(Location from, LocalDateTime startTime,
                            List<Location> vias,
                            Location to, LocalDateTime endTime) {
        BigDecimal dist = BigDecimal.ZERO;
        Location last = from;

        for (Location via : vias) {
            dist = dist.add(last.distanceTo(via));
            last = via;
        }

        return BASIC_COSTS.add(type.timeCosts(startTime, endTime))
                          .add(type.distanceCosts(dist.add(last.distanceTo(to)).toBigInteger(), electric));
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;
        StadtmobilCar that = (StadtmobilCar) o;
        return seats == that.seats && type == that.type && electric == that.electric && Objects.equals(plate, that.plate);
    }

    @Override
    public int hashCode() {
        return Objects.hash(seats, type, electric, plate);
    }

    public enum Type {
        // Electric cars: 3 ct/km less (Tarif- und Gebührenordnung valid from 01.01.2027), same time tariff per class.
        // Source: stadtmobil Karlsruhe "Preise & Tarife" (stand 2026/05/01) and its online Tarifrechner (Verbrenner).
        //  hour, night hour (0-7 Uhr), 24 hours, weekend (Fr 17 - Mo 7 Uhr), week, km (up to 100 km), km (from 101 km)
        A(120, 80, 2100, 4200, 11600, 25, 19),
        B(150, 80, 2300, 4600, 12600, 25, 19),
        C(180, 80, 2500, 5000, 13600, 27, 21),
        D(220, 80, 2800, 5600, 14600, 29, 23),
        E(240, 80, 3000, 6000, 15600, 30, 24),
        F(280, 80, 3500, 7000, 17600, 32, 26),
        G(380, 80, 4400, 8800, 21600, 36, 30),
        H(480, 80, 4900, 9800, 24600, 38, 32);

        /** Rough usable range of an electric car of this class (motorway, winter, with 25 % reserve). Estimates. */
        public int typicalElectricRangeKm() {
            return switch (this) {
                case A -> 100;
                case B -> 110;
                case C -> 150;
                case D -> 200;
                case E -> 250;
                case F, G -> 270;
                case H -> 250;
            };
        }

        private static final BigDecimal ELECTRIC_DISCOUNT_PER_KM = BigDecimal.valueOf(3, 2);

        private final BigDecimal hourPrice;
        private final BigDecimal nightHourPrice;
        private final BigDecimal dayPrice;
        private final BigDecimal weekendPrice;
        private final BigDecimal weekPrice;
        private final BigDecimal costsUpTo100km;
        private final BigDecimal costsAbove100km;

        Type(int hourPrice, int nightHourPrice,
             int dayPrice, int weekendPrice, int weekPrice,
             long costsUpTo100km, long costsAbove100km) {
            this.hourPrice = BigDecimal.valueOf(hourPrice, 2);
            this.nightHourPrice = BigDecimal.valueOf(nightHourPrice, 2);
            this.dayPrice = BigDecimal.valueOf(dayPrice, 2);
            this.weekendPrice = BigDecimal.valueOf(weekendPrice, 2);
            this.weekPrice = BigDecimal.valueOf(weekPrice, 2);
            this.costsUpTo100km = BigDecimal.valueOf(costsUpTo100km, 2);
            this.costsAbove100km = BigDecimal.valueOf(costsAbove100km, 2);
        }

        /**
         * Cheapest price for a booking, following the stadtmobil Tarifrechner:
         * <ul>
         *   <li>the start is rounded down to a quarter of an hour,</li>
         *   <li>started hours are billed completely; within an hour the minutes between 0 and 7 o'clock are charged at
         *       the night rate and the others at the hour rate,</li>
         *   <li>alternatively 24 hours, a weekend (Fri 17:00 - Mon 07:00) or a week can be booked,</li>
         *   <li>the cheapest combination is used.</li>
         * </ul>
         */
        public BigDecimal timeCosts(LocalDateTime startTime, LocalDateTime endTime) {
            LocalDateTime start = startTime.truncatedTo(ChronoUnit.HOURS)
                    .plusMinutes(startTime.getMinute() / 15 * 15);

            Map<LocalDateTime, BigDecimal> dp = new HashMap<>();
            dp.put(start, BigDecimal.ZERO);

            PriorityQueue<LocalDateTime> queue = new PriorityQueue<>();
            queue.add(start);
            Set<LocalDateTime> settled = new HashSet<>();
            BigDecimal best = null;

            while (!queue.isEmpty()) {
                LocalDateTime current = queue.poll();
                if (!settled.add(current)) continue;
                BigDecimal currentCost = dp.get(current);

                if (!current.equals(start) && !current.isBefore(endTime)) {
                    if (best == null || currentCost.compareTo(best) < 0) best = currentCost;
                    continue;
                }

                relax(dp, queue, current.plusHours(1), currentCost.add(hourCosts(current)));
                relax(dp, queue, current.plusHours(24), currentCost.add(dayPrice));

                if (isWeekendTariffStart(current)) {
                    relax(dp, queue, nextMonday7am(current), currentCost.add(weekendPrice));
                }

                relax(dp, queue, current.plusDays(7), currentCost.add(weekPrice));
            }

            return best.setScale(2, RoundingMode.HALF_UP);
        }

        /** Price of the hour starting at the given time; minutes from 0 to 7 o'clock are charged at the night rate. */
        private BigDecimal hourCosts(LocalDateTime hourStart) {
            int nightMinutes = 0;
            for (int i = 0; i < 60; i++) {
                if (hourStart.plusMinutes(i).getHour() < 7) nightMinutes++;
            }
            return nightHourPrice.multiply(BigDecimal.valueOf(nightMinutes))
                    .add(hourPrice.multiply(BigDecimal.valueOf(60 - nightMinutes)))
                    .divide(BigDecimal.valueOf(60), 6, RoundingMode.HALF_UP);
        }

        /** Kilometer costs of an electric car: 3 ct less per km than the combustion car of the same class. */
        public BigDecimal distanceCosts(BigInteger kilometers, boolean electric) {
            BigDecimal costs = distanceCosts(kilometers);
            return electric ? costs.subtract(ELECTRIC_DISCOUNT_PER_KM.multiply(new BigDecimal(kilometers))) : costs;
        }

        public BigDecimal distanceCosts(BigInteger kilometers) {
            if (kilometers.compareTo(BigInteger.valueOf(100)) > 0) {
                return costsUpTo100km.multiply(BigDecimal.valueOf(100))
                        .add(costsAbove100km.multiply(new BigDecimal(kilometers.subtract(BigInteger.valueOf(100)))));
            } else {
                return costsUpTo100km.multiply(new BigDecimal(kilometers));
            }
        }

        private static void relax(Map<LocalDateTime, BigDecimal> dp,
                                  PriorityQueue<LocalDateTime> queue,
                                  LocalDateTime time,
                                  BigDecimal cost) {
            if (cost.compareTo(dp.getOrDefault(time, BigDecimal.valueOf(Double.MAX_VALUE))) < 0) {
                dp.put(time, cost);
                queue.add(time);
            }
        }

        private static boolean isWeekendTariffStart(LocalDateTime time) {
            DayOfWeek d = time.getDayOfWeek();
            LocalTime t = time.toLocalTime();

            return (d == DayOfWeek.FRIDAY && !t.isBefore(LocalTime.of(17, 0)))
                    || (d == DayOfWeek.SATURDAY)
                    || (d == DayOfWeek.SUNDAY)
                    || (d == DayOfWeek.MONDAY && t.isBefore(LocalTime.of(7, 0)));
        }

        private static LocalDateTime nextMonday7am(LocalDateTime time) {
            LocalDate date = time.toLocalDate();
            while (date.getDayOfWeek() != DayOfWeek.MONDAY) {
                date = date.plusDays(1);
            }
            return LocalDateTime.of(date, LocalTime.of(7, 0));
        }
    }
}
