package de.mee02.dance.complan.registration.api;

import java.util.List;

/** Personal data. Everybody may read and change their own; rights over others come from roles ({@link Permission}). */
public interface ProfileRepository {
    /** The diets a person can choose from. */
    List<Diet> diets();

    /** Fields the actor may not see are {@linkplain Restricted#hidden() hidden}. */
    Versioned<Profile> profile(PersonId actor, PersonId person);

    /** Only the person themselves can change their data. */
    Versioned<Profile> updateProfile(PersonId actor, PersonId person, ProfileUpdate update, int expectedVersion);

    /** @throws ForbiddenException without {@link Permission#PROFILE_READ_CARS} over the owner */
    List<Versioned<CarData>> cars(PersonId actor, PersonId owner);

    /** Creates the car ({@code expectedVersion} null) or changes it; only the owner can. */
    Versioned<CarData> saveCar(PersonId actor, CarUpdate car, Integer expectedVersion);

    void deleteCar(PersonId actor, CarId car, int expectedVersion);
}
