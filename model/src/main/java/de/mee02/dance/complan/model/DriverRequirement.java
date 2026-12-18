package de.mee02.dance.complan.model;

import java.time.LocalDate;

/**
 * What a driver has to fulfil to drive a car: a minimum age and a minimum time of holding a driving licence.
 */
public record DriverRequirement(int minAge, int minLicenseYears) {
    /** Any adult with a driving licence. */
    public static final DriverRequirement STANDARD = new DriverRequirement(18, 0);
    /** "2 Jahre EU-Führerscheinbesitz" (e.g. the 9 seaters and the transporters). */
    public static final DriverRequirement TWO_YEARS = new DriverRequirement(18, 2);
    /** "25 Jahren zzgl. 2 Jahre EU-Führerscheinbesitz" (e.g. the Tesla, the large estates, the 7 seaters of class G). */
    public static final DriverRequirement FROM_25_PLUS_2 = new DriverRequirement(25, 2);

    public boolean isMetBy(Person person, LocalDate date) {
        return person.ageOn(date) >= minAge
                && !person.licenseSince().isAfter(date)
                && person.licenseYearsOn(date) >= minLicenseYears;
    }
}
