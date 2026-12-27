-- Invented data for the tests. Ids follow from the order of the inserts.
INSERT INTO place (name, lat, lng) VALUES ('Venue Ulm', 48.38333, 9.95682), ('Waldbronn', 48.93000, 8.43000);
INSERT INTO accommodation (description) VALUES ('none');
INSERT INTO diet (description) VALUES ('vegetarian'), ('vegan');
INSERT INTO person (short_name, first_name, last_name, birth_date, accommodation, license_since, comfort_class,
                    comfort_seats, home_address, home_lat, home_lng) VALUES
    ('P01', 'Erika', 'Mustermann', '2000-01-01', 1, '2018-03-04', 'G', 9, 'Teststrasse 1, Karlsruhe', 49.00500, 8.41000),  -- 1
    ('P02', 'Max', 'Musterfrau', '2001-02-03', 1, NULL, 'H', 5, NULL, NULL, NULL),                                          -- 2
    ('P3', 'Maxi', 'Muster', '1990-12-31', 1, '2010-06-06', 'H', 5, NULL, NULL, NULL),                                      -- 3 coach of A
    ('ORG', 'Olga', 'Organisiert', '1985-05-05', 1, NULL, 'H', 5, NULL, NULL, NULL),                                        -- 4 organizer
    ('ADM', 'Adam', 'Admin', '1980-08-08', 1, NULL, 'H', 5, NULL, NULL, NULL),                                              -- 5 admin
    ('P06', 'Paula', 'Probe', '2002-02-02', 1, NULL, 'H', 5, NULL, NULL, NULL),                                             -- 6 team B
    ('OB', 'Otto', 'Orga B', '1986-06-06', 1, NULL, 'H', 5, NULL, NULL, NULL);                                              -- 7 organizer of B
INSERT INTO person_diet (person_id, diet_id) VALUES (1, 1);
INSERT INTO car (owner, seats, drive, make, priority, electric_range_km, cost_per_km) VALUES
    (3, 4, 'electric', 'Testmodell E', 2, 200, 0.20),
    (3, 5, 'combustion', 'Testmodell V', 1, NULL, 0.25);
INSERT INTO team (letter, league) VALUES ('A', 'OL'), ('B', 'RL');                                                           -- 1, 2
INSERT INTO member (person, team) VALUES (1, 1), (2, 1), (6, 2);
INSERT INTO coach (person, team) VALUES (3, 1);
-- roles 1 coach, 2 organizer, 3 admin exist from V3
INSERT INTO person_role (person, role, team) VALUES (3, 1, 1), (4, 2, NULL), (5, 3, NULL), (7, 2, 2);
INSERT INTO event (name, venue) VALUES ('Test Event', 1);
INSERT INTO competition (event, team, starts_at, ends_at) VALUES
    (1, 1, '2099-01-31 08:30', '2099-01-31 18:15'),   -- 1
    (1, 1, '2099-02-01 10:00', '2099-02-01 17:45'),   -- 2
    (1, 2, '2099-01-31 09:00', '2099-01-31 17:00');   -- 3
INSERT INTO competition_person (competition, person) VALUES (1, 1), (1, 2), (1, 3), (2, 1), (2, 3), (3, 6);
INSERT INTO stadtmobil_template (vehicle_class, seats, electric, min_age, min_license_years, copies) VALUES
    ('G', 9, false, 18, 2, 2),
    ('D', 5, true, 18, 0, 1);
