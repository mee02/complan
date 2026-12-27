-- V2: English names for everything, plus the data the trip planner needs.
-- Flyway runs it in one transaction (needs PostgreSQL 18 or newer).
-- Nothing is dropped except the view, which is recreated under its new name; all data is kept.

----------------------------------------------------------------------------------------------------
-- 1. Renames
----------------------------------------------------------------------------------------------------

-- types
ALTER TYPE public.antrieb RENAME TO drive_type;
ALTER TYPE public.drive_type RENAME VALUE 'elektro' TO 'electric';
ALTER TYPE public.drive_type RENAME VALUE 'verbrenner' TO 'combustion';
ALTER TYPE public.liga RENAME TO league;                        -- values (LL, OL, RL, 2BL, 1BL) are kept

-- the view depends on the tables and columns below: drop and recreate it at the end
DROP VIEW public.ernaehrungs_zahlen;

-- tables
ALTER TABLE public.auto RENAME TO car;
ALTER TABLE public.ernaehrung RENAME TO diet;
ALTER TABLE public.mitglied RENAME TO member;
ALTER TABLE public.paar RENAME TO couple;
ALTER TABLE public.person_ernaehrung RENAME TO person_diet;
ALTER TABLE public.trainer RENAME TO coach;
ALTER TABLE public.unterbringung RENAME TO accommodation;

-- columns
ALTER TABLE public.car RENAME COLUMN besitzer TO owner;
ALTER TABLE public.car RENAME COLUMN sitze TO seats;
ALTER TABLE public.car RENAME COLUMN antrieb TO drive;
ALTER TABLE public.car RENAME COLUMN fabrikat TO make;
ALTER TABLE public.car RENAME COLUMN prio TO priority;
ALTER TABLE public.diet RENAME COLUMN beschreibung TO description;
ALTER TABLE public.accommodation RENAME COLUMN beschreibung TO description;
ALTER TABLE public.person RENAME COLUMN kurzname TO short_name;
ALTER TABLE public.person RENAME COLUMN vorname TO first_name;
ALTER TABLE public.person RENAME COLUMN nachname TO last_name;
ALTER TABLE public.person RENAME COLUMN geburtsdatum TO birth_date;
ALTER TABLE public.person RENAME COLUMN unterbringung TO accommodation;
ALTER TABLE public.person_diet RENAME COLUMN ernaehrung_id TO diet_id;
ALTER TABLE public.team RENAME COLUMN buchstabe TO letter;
ALTER TABLE public.team RENAME COLUMN liga TO league;

-- the short name is no longer blank-padded to four characters (JDBC would return 'AB  ' for 'AB')
ALTER TABLE public.person ALTER COLUMN short_name TYPE character varying(4);

-- primary keys, unique keys, checks and foreign keys
ALTER TABLE public.car RENAME CONSTRAINT auto_pkey TO car_pkey;
ALTER TABLE public.car RENAME CONSTRAINT sitze_positiv TO seats_positive;
ALTER TABLE public.car RENAME CONSTRAINT auto_besitzer_fkey TO car_owner_fkey;
ALTER TABLE public.diet RENAME CONSTRAINT ernaehrung_pkey TO diet_pkey;
ALTER TABLE public.member RENAME CONSTRAINT mitglied_pkey TO member_pkey;
ALTER TABLE public.member RENAME CONSTRAINT mitglied_person_fkey TO member_person_fkey;
ALTER TABLE public.member RENAME CONSTRAINT mitglied_team_fkey TO member_team_fkey;
ALTER TABLE public.couple RENAME CONSTRAINT paar_pkey TO couple_pkey;
ALTER TABLE public.couple RENAME CONSTRAINT paar_person_1 TO couple_person_1_key;
ALTER TABLE public.couple RENAME CONSTRAINT paar_person_2 TO couple_person_2_key;
ALTER TABLE public.couple RENAME CONSTRAINT paar_not_one TO couple_distinct;
ALTER TABLE public.couple RENAME CONSTRAINT paar_person_1_fkey TO couple_person_1_fkey;
ALTER TABLE public.couple RENAME CONSTRAINT paar_person_2_fkey TO couple_person_2_fkey;
ALTER TABLE public.person RENAME CONSTRAINT person_kurzname_key TO person_short_name_key;
ALTER TABLE public.person RENAME CONSTRAINT person_unterbringung_fkey TO person_accommodation_fkey;
ALTER TABLE public.person_diet RENAME CONSTRAINT comb_unique TO person_diet_unique;
ALTER TABLE public.person_diet RENAME CONSTRAINT person_ernaehrung_ernaehrung_id_fkey TO person_diet_diet_id_fkey;
ALTER TABLE public.person_diet RENAME CONSTRAINT person_ernaehrung_person_id_fkey TO person_diet_person_id_fkey;
ALTER TABLE public.team RENAME CONSTRAINT team_buchstabe_key TO team_letter_key;
ALTER TABLE public.coach RENAME CONSTRAINT trainer_pkey TO coach_pkey;
ALTER TABLE public.coach RENAME CONSTRAINT trainer_person_fkey TO coach_person_fkey;
ALTER TABLE public.coach RENAME CONSTRAINT trainer_team_fkey TO coach_team_fkey;
ALTER TABLE public.accommodation RENAME CONSTRAINT unterbringung_pkey TO accommodation_pkey;

-- NOT NULL constraints have names since PostgreSQL 18 (this script needs PostgreSQL 18 or newer)
ALTER TABLE public.car RENAME CONSTRAINT auto_id_not_null TO car_id_not_null;
ALTER TABLE public.car RENAME CONSTRAINT auto_besitzer_not_null TO car_owner_not_null;
ALTER TABLE public.car RENAME CONSTRAINT auto_sitze_not_null TO car_seats_not_null;
ALTER TABLE public.car RENAME CONSTRAINT auto_antrieb_not_null TO car_drive_not_null;
ALTER TABLE public.car RENAME CONSTRAINT auto_fabrikat_not_null TO car_make_not_null;
ALTER TABLE public.car RENAME CONSTRAINT auto_prio_not_null TO car_priority_not_null;
ALTER TABLE public.diet RENAME CONSTRAINT ernaehrung_id_not_null TO diet_id_not_null;
ALTER TABLE public.diet RENAME CONSTRAINT ernaehrung_beschreibung_not_null TO diet_description_not_null;
ALTER TABLE public.member RENAME CONSTRAINT mitglied_id_not_null TO member_id_not_null;
ALTER TABLE public.member RENAME CONSTRAINT mitglied_person_not_null TO member_person_not_null;
ALTER TABLE public.member RENAME CONSTRAINT mitglied_team_not_null TO member_team_not_null;
ALTER TABLE public.couple RENAME CONSTRAINT paar_id_not_null TO couple_id_not_null;
ALTER TABLE public.couple RENAME CONSTRAINT paar_person_1_not_null TO couple_person_1_not_null;
ALTER TABLE public.couple RENAME CONSTRAINT paar_person_2_not_null TO couple_person_2_not_null;
ALTER TABLE public.person RENAME CONSTRAINT person_unterbringung_not_null TO person_accommodation_not_null;
ALTER TABLE public.person RENAME CONSTRAINT person_kurzname_not_null TO person_short_name_not_null;
ALTER TABLE public.person_diet RENAME CONSTRAINT person_ernaehrung_person_id_not_null TO person_diet_person_id_not_null;
ALTER TABLE public.person_diet RENAME CONSTRAINT person_ernaehrung_ernaehrung_id_not_null TO person_diet_diet_id_not_null;
ALTER TABLE public.team RENAME CONSTRAINT team_buchstabe_not_null TO team_letter_not_null;
ALTER TABLE public.coach RENAME CONSTRAINT trainer_id_not_null TO coach_id_not_null;
ALTER TABLE public.coach RENAME CONSTRAINT trainer_person_not_null TO coach_person_not_null;
ALTER TABLE public.coach RENAME CONSTRAINT trainer_team_not_null TO coach_team_not_null;
ALTER TABLE public.accommodation RENAME CONSTRAINT unterbringung_id_not_null TO accommodation_id_not_null;
ALTER TABLE public.accommodation RENAME CONSTRAINT unterbringung_beschreibung_not_null TO accommodation_description_not_null;

-- identity sequences
ALTER SEQUENCE public.auto_id_seq RENAME TO car_id_seq;
ALTER SEQUENCE public.ernaehrung_id_seq RENAME TO diet_id_seq;
ALTER SEQUENCE public.mitglied_id_seq RENAME TO member_id_seq;
ALTER SEQUENCE public.paar_id_seq RENAME TO couple_id_seq;
ALTER SEQUENCE public.trainer_id_seq RENAME TO coach_id_seq;
ALTER SEQUENCE public.unterbringung_id_seq RENAME TO accommodation_id_seq;

CREATE VIEW public.diet_counts AS
 SELECT count(*) AS person_count,
    diet.description AS diet
   FROM (public.person_diet
     JOIN public.diet ON ((person_diet.diet_id = diet.id)))
  GROUP BY diet.id
  ORDER BY (count(*)) DESC;

----------------------------------------------------------------------------------------------------
-- 2. New data for the planner
----------------------------------------------------------------------------------------------------

-- classes of Stadtmobil cars and of the cars people feel comfortable with
CREATE TYPE public.vehicle_class AS ENUM ('A', 'B', 'C', 'D', 'E', 'F', 'G', 'H');

-- named places such as Waldbronn, Pforzheim or a venue
CREATE TABLE public.place (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name character varying NOT NULL UNIQUE,
    lat numeric(7, 5) NOT NULL CONSTRAINT place_lat_range CHECK (lat BETWEEN -90 AND 90),
    lng numeric(8, 5) NOT NULL CONSTRAINT place_lng_range CHECK (lng BETWEEN -180 AND 180)
);

ALTER TABLE public.person
    ADD COLUMN license_since date,                                   -- NULL: no driving licence
    ADD COLUMN comfort_class public.vehicle_class NOT NULL DEFAULT 'H',
    ADD COLUMN comfort_seats smallint NOT NULL DEFAULT 5 CONSTRAINT person_comfort_seats_positive CHECK (comfort_seats > 0),
    ADD COLUMN home_lat numeric(7, 5) CONSTRAINT person_home_lat_range CHECK (home_lat BETWEEN -90 AND 90),
    ADD COLUMN home_lng numeric(8, 5) CONSTRAINT person_home_lng_range CHECK (home_lng BETWEEN -180 AND 180),
    ADD CONSTRAINT person_home_complete CHECK ((home_lat IS NULL) = (home_lng IS NULL));   -- NULL: no home known

ALTER TABLE public.car
    ADD COLUMN electric_range_km integer CONSTRAINT car_range_positive CHECK (electric_range_km > 0),
    ADD COLUMN cost_per_km numeric(4, 2) NOT NULL DEFAULT 0.25 CONSTRAINT car_cost_per_km_not_negative CHECK (cost_per_km >= 0);

-- PLACEHOLDER: the range of the electric cars that already exist is not known; 150 km is a cautious guess.
-- Correct it per car:  UPDATE car SET electric_range_km = ... WHERE id = ...;
UPDATE public.car SET electric_range_km = 150 WHERE drive = 'electric';

ALTER TABLE public.car
    ADD CONSTRAINT car_range_only_for_electric CHECK ((drive = 'electric') = (electric_range_km IS NOT NULL));

CREATE TABLE public.event (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name character varying NOT NULL UNIQUE,
    venue bigint NOT NULL REFERENCES public.place (id)
);

CREATE TABLE public.competition (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    event bigint NOT NULL REFERENCES public.event (id),
    team smallint NOT NULL REFERENCES public.team (id),
    starts_at timestamp NOT NULL,                                    -- local time
    ends_at timestamp NOT NULL,
    CONSTRAINT competition_ends_after_start CHECK (ends_at > starts_at)
);

-- who takes part in a competition (by default the members and coaches of the team)
CREATE TABLE public.competition_person (
    competition bigint NOT NULL REFERENCES public.competition (id),
    person bigint NOT NULL REFERENCES public.person (id),
    PRIMARY KEY (competition, person)
);

-- how a person takes part in an event
CREATE TABLE public.participation (
    event bigint NOT NULL REFERENCES public.event (id),
    person bigint NOT NULL REFERENCES public.person (id),
    provides_car boolean NOT NULL DEFAULT false,
    stays_overnight boolean NOT NULL DEFAULT false,
    needs_hotel boolean NOT NULL DEFAULT false,
    travels_there_with_team boolean NOT NULL DEFAULT true,
    travels_back_with_team boolean NOT NULL DEFAULT true,
    coming_from bigint REFERENCES public.place (id),                 -- NULL: Südwerk Karlsruhe
    going_to bigint REFERENCES public.place (id),                    -- NULL: Südwerk Karlsruhe
    PRIMARY KEY (event, person),
    CONSTRAINT participation_hotel_needs_overnight CHECK (stays_overnight OR NOT needs_hotel)
);

-- the Stadtmobil cars the planner may use: kinds of cars, and how many of each it may assume to be free
CREATE TABLE public.stadtmobil_template (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    vehicle_class public.vehicle_class NOT NULL,
    seats smallint NOT NULL CONSTRAINT stadtmobil_template_seats_positive CHECK (seats > 0),
    electric boolean NOT NULL DEFAULT false,
    min_age smallint NOT NULL DEFAULT 18,
    min_license_years smallint NOT NULL DEFAULT 0,
    copies smallint NOT NULL DEFAULT 1 CONSTRAINT stadtmobil_template_copies_positive CHECK (copies > 0)
);
