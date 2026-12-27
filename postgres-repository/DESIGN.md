# Rethinking the Postgres repository (basis for the web UI)

Status: **implemented** (see section 10 for where the implementation differs from this text). Decisions taken so far: participation is entered **per event (travel details) and
per competition (availability)**; **authentication is out of scope** (the caller passes the acting person);
this step is **design only**. Answers to the open questions are in section 9.

## 1. What exists and why it does not carry a web UI

| Today | Problem for a web UI |
|---|---|
| One interface, `PlanningRepository`, in `model`; `loadEvent(name)` returns the planner's `Event` aggregate | Read-only, shaped for the solver. Its records have no ids and no version, `Person` and `PrivateCar` point at each other, `Person` equality is the short name. You cannot load, edit and save these. |
| Everything is loaded for every call (all people, all cars, all teams) | Fine for a planner run, wrong for "show me my profile". |
| `connection.setReadOnly(true)` and about six separate queries | Read-only is not a snapshot. While users edit, one `loadEvent` can see half of a change (e.g. a car owner without the car). Needs `REPEATABLE READ`. |
| `participation` row exists = person takes part; no row = nothing | The UI needs a fourth state, "has not answered yet", and the planner must not mistake it for "not coming". |
| `competition_person` is a plain nomination | Availability ("can I come?") and lineup ("organizers put me in") are different facts; today only the second exists. |
| No `updated_at`, no version, no deadline, no lock | Two browser tabs silently overwrite each other; users can change answers after the plan is made. |
| `DriverManager.getConnection` per call, settings via ServiceLoader/env | No pool, no transaction scope across several operations. |
| Migrations are run by hand (`psql --single-transaction`), test code runs the scripts itself | The web app and the tests need the same, automatic path to a current schema. |
| Personal data (birth date, home coordinates, diet, licence date) sits in the same rows and queries as planning data | Needs an explicit rule who may read what. |

## 2. Target structure

```
model                  planner domain (unchanged: Event, Person, PrivateCar, ...) + PlanningRepository (read, for the solver)
registration-api  NEW  plain interfaces + records for the web UI: ids, versions, commands, typed errors. No dependency on model.
postgres-repository    implements BOTH PlanningRepository and the registration-api interfaces on one schema
web-ui (later)         depends on registration-api only
```

Why a separate API module instead of extending `PlanningRepository`: the planner wants an immutable, fully linked graph
for one event; the UI wants small, id-addressed, versioned objects and writes. Forcing both through the same types is
what makes today's model hard to edit. The Postgres module is the only place that knows both shapes, and the planner
read side keeps its current mapping code (with the snapshot fix below).

## 3. registration-api (sketch)

All methods take the **acting person** first (`PersonId actor`). Without authentication the caller is trusted; the
access rules (section 6) live in the repository, so adding real login later changes nothing here.

```java
record PersonId(long value) {}  record EventId(long value) {}  record CompetitionId(long value) {}
record Versioned<T>(T value, int version) {}

interface ProfileRepository {
    Versioned<Profile> profile(PersonId actor, PersonId person);                    // actor == person, or organizer (no birth date/diet)
    Versioned<Profile> updateProfile(PersonId actor, ProfileUpdate update, int expectedVersion);
    List<Versioned<CarData>> cars(PersonId owner);
    Versioned<CarData> saveCar(PersonId actor, CarUpdate car, Integer expectedVersion);   // null = create
    void deleteCar(PersonId actor, CarId car, int expectedVersion);
}

interface RegistrationRepository {
    List<EventSummary> openEvents(PersonId person);                                  // with own answer state and deadline
    EventForm form(PersonId actor, EventId event);                                   // event, my competitions, my current answers
    Versioned<EventAnswer> saveEventAnswer(PersonId actor, EventId event, EventAnswerUpdate a, Integer expectedVersion);
    Versioned<Availability> saveAvailability(PersonId actor, CompetitionId c, Answer answer, String comment, Integer expectedVersion);
}

interface ManagementRepository {           // second step, same module; every method checks a permission
    Overview overview(PersonId actor, EventId event);                                // needs RESPONSES_READ
    void setLineup(PersonId actor, CompetitionId c, Set<PersonId> people);           // needs LINEUP_EDIT
    void setPlanLocked(PersonId actor, EventId event, boolean locked);               // needs EVENT_LOCK
    void setDeadline(PersonId actor, EventId event, Instant deadline);               // needs EVENT_LOCK
    void assignRole(PersonId actor, PersonId person, RoleId role, Optional<TeamId> scope);   // needs ROLES_MANAGE
}
```

Errors are typed, not `IllegalStateException`: `ConflictException` (version mismatch: reload and retry),
`ValidationException(field, message)` (maps to a form field), `ForbiddenException`, `NotFoundException`,
`EventClosedException` (deadline passed or plan locked).

Validation exists twice on purpose: CHECK constraints are the safety net (already there: seats > 0, hotel implies
overnight, electric range only for electric cars), the repository validates first so the UI gets field-level messages
instead of a constraint-violation string.

## 4. Schema V3 (additive; no data is lost)

Personal data
- `person`: `version int NOT NULL DEFAULT 0`, `updated_at timestamptz`, `updated_by bigint`. The 4-character
  `short_name` stays the business key the planner uses; the **UI uses the numeric `id`**, never the short name.
- `car`: same version/updated columns.
- Home location stays on `person` as lat/lng for now. Open question 3 covers how a user enters it.

Per event (`participation` becomes the *answer*)
- `participation`: add `answered_at timestamptz NOT NULL DEFAULT now()`, `version`, `comment text`.
  **A row means "has answered".** Not answered = no row.
- `event`: add `registration_deadline timestamptz` (NULL = none), `plan_locked boolean NOT NULL DEFAULT false`.
  A user may create and change their own answers **while `NOT plan_locked AND (deadline IS NULL OR now() < deadline)`**.
  Afterwards the repository throws `EventClosedException` until someone with `EVENT_LOCK` unlocks the plan or moves the
  deadline. Before that moment answers are freely changeable, as often as wanted.

Access control (RBAC; see section 6)
```sql
CREATE TABLE role (id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY, name varchar NOT NULL UNIQUE);
CREATE TABLE role_permission (
    role bigint NOT NULL REFERENCES role(id),
    permission varchar NOT NULL,        -- one of the Permission enum constants; checked in code and by a CHECK list
    PRIMARY KEY (role, permission)
);
CREATE TABLE person_role (
    person bigint NOT NULL REFERENCES person(id),
    role bigint NOT NULL REFERENCES role(id),
    team smallint REFERENCES team(id),  -- NULL: the role applies to everybody, else only to members/coaches of this team
    UNIQUE NULLS NOT DISTINCT (person, role, team)
);
```
Seed roles (editable data): `coach` (diet and licence of own team), `organizer` (lineup, responses, lock),
`admin` (everything incl. role assignment).

Home address
- `person`: add `home_address text` next to `home_lat/home_lng`, with `CHECK ((home_address IS NULL) = (home_lat IS NULL))`.
  The same pattern (`address text` on `place`) serves free-text travel origins and destinations: the UI submits
  text plus the coordinates the backend geocoded; the repository stores both and never calls a geocoder.

Per competition (new)
```sql
CREATE TYPE availability AS ENUM ('yes', 'maybe', 'no');
CREATE TABLE competition_availability (
    competition bigint NOT NULL REFERENCES competition(id),
    person bigint NOT NULL REFERENCES person(id),
    answer availability NOT NULL,
    comment text,
    answered_at timestamptz NOT NULL DEFAULT now(),
    version int NOT NULL DEFAULT 0,
    PRIMARY KEY (competition, person)
);
```
- Anybody may answer for any competition of an open event (no team restriction); only the lineup is restricted.
- `competition_person` stays and keeps its meaning: **the lineup the organizers decided**. That is what the planner
  reads. Availability informs it, it does not replace it. Add `nominated_by`, `nominated_at` for traceability.
- Planner rule (new, in `loadEvent`): only people with a `participation` row are planned; people who are in the lineup
  but have no answer are reported (return value or log), not silently planned as defaults. People who answered `no`
  for a competition but are in the lineup are reported as a conflict.

Defaults encoded in the reader (`coming_from IS NULL` = Südwerk Karlsruhe) stay in SQL as NULL, but the API exposes
them as an explicit `Place` choice so the form can show "Südwerk Karlsruhe (default)".

## 5. Concurrency, transactions, snapshots

- Optimistic locking: `UPDATE ... SET version = version + 1 WHERE id = ? AND version = ?`; zero rows updated means
  `ConflictException`. No long-lived locks, works across browser tabs and users.
- One method = one transaction, opened inside the repository from a `DataSource` (HikariCP). `ConnectionSource` goes
  away; `PostgresPlanningRepository` takes a `DataSource` too.
- `loadEvent` runs in `REPEATABLE READ, READ ONLY` so the planner sees one consistent state while people keep editing.
- Whole-set operations (`setLineup`, `saveCar` priorities) are delete-and-insert inside the transaction.

## 6. Privacy

Birth date, diet, licence date and home address/coordinates are personal data (GDPR).

RBAC: roles are data (tables above), **permissions are code** (an enum in `registration-api`), so a new permission is
a code change and a new role is not:
`PROFILE_READ_BASIC` (name, short name), `PROFILE_READ_DIET`, `PROFILE_READ_BIRTH_DATE`, `PROFILE_READ_LICENSE`,
`PROFILE_READ_HOME`, `RESPONSES_READ`, `LINEUP_EDIT`, `EVENT_LOCK`, `ROLES_MANAGE`.
- A person always has every read and write right over **their own** data; that is implicit and not stored.
- Rights over others come from `person_role`, optionally limited to a team: "coach of team A may read diets of
  members of team A" is `person_role(person, coach, team A)` plus `role_permission(coach, PROFILE_READ_DIET)`.
- Each call resolves the actor's permissions once (`Access access = permissions.of(actor)`) and the repository
  *redacts* instead of failing for reads: the `Profile` record returns `Optional.empty()` for fields the actor may not
  see; writes without permission throw `ForbiddenException`.
- Nobody but the person can write profile data; `ROLES_MANAGE` is the only way to grant rights.
- The planner needs birth date and licence date (Stadtmobil rules) and home; that is the one read path with full
  access and it never goes through the web UI.
- Never log profile contents; errors carry field names, not values.

## 7. Migrations and testing

- Adopt **Flyway**. Scripts move to `db/migration/` (`V1`, `V2` keep their names and content, so existing databases
  are baselined at 2), `V3` is the above. The web app migrates at start-up; tests use the same call instead of
  `TestDatabase.run`. The PostgreSQL 18 requirement of V2 (named NOT NULL constraints) stays and is documented.
- Technology: **plain JDBC with a small helper** (named parameters, row mapper). The project uses JPMS, where
  Hibernate/jOOQ need extra module descriptors and reflection opens; the schema is about 15 tables. Revisit if the
  web part grows.
- Tests (Testcontainers, as now): optimistic conflict, deadline/lock, "may only edit own data", unanswered vs. `no`,
  planner snapshot not seeing a half-written update (two connections), migration V2 to V3 on a database with data.

## 8. Order of work

1. Flyway + move scripts; tests use it. (No behaviour change.)
2. `registration-api` module and V3 (versions, answered_at, deadline, availability, RBAC tables, address columns).
3. `ProfileRepository` and `RegistrationRepository` implementations with tests.
4. Planner read side: snapshot isolation, unanswered/conflict reporting, `DataSource` instead of `ConnectionSource`.
5. `ManagementRepository` (lineup, lock, deadline, role assignment).
6. Web UI (separate module) on top of `registration-api`.

## 9. Decisions on the open questions

1. Anybody may answer for any competition of an open event. Only the lineup is restricted (`LINEUP_EDIT`).
2. "Maybe" is **not** planned: only `yes` plus a lineup entry counts. Organizers see maybes in the overview.
3. Free address for home and travel origins. **Geocoding is done in the backend** (a `Geocoder` interface next to
   `CarFinder`, cached), because addresses are personal data and API keys/rate limits must not reach the browser.
   The UI shows the resolved position for confirmation; the repository stores address text and coordinates only.
4. Role based access control instead of an organizer flag (section 4 and 6).
5. No changes after the lock or deadline unless unlocked; before that, changes are free (section 4).
6. Legacy tables (`couple`, `person_diet`, `diet`, `accommodation`) stay as they are for future features. Diet is read
   through `PROFILE_READ_DIET`; the profile API exposes diet and accommodation of the person themselves.

Cars: seeing another person's cars is guarded by its own permission, `PROFILE_READ_CARS` (decided; it replaces the
earlier proposal of showing only seats and drive type). Own cars are always visible.

## 10. Implementation notes

Built: `registration-api` module, `db/migration/V1..V3` (Flyway), `Database` (Hikari pool, migrate, baseline),
`PostgresProfileRepository`, `PostgresRegistrationRepository`, `PostgresManagementRepository`, and the planner read side
(`PostgresPlanningRepository` on a `DataSource`, one `REPEATABLE READ` read-only snapshot, `warnings(eventName)`).
Tests (Testcontainers; each test on its own copy of a migrated, seeded database): 48 in the module, the whole build passes.
The migrations were also run on the module path (not only the class path) against a real Postgres 18.

Differences from the text above:
- Without `PROFILE_READ_BASIC` over a person, `profile()` throws `ForbiddenException` (also for ids that do not exist, so the
  error does not reveal who exists); the other fields are `Restricted` and come back hidden.
- Licence date, comfort class and comfort seats are one `Restricted<LicenseData>` guarded by `PROFILE_READ_LICENSE`.
- Role permissions can be limited to a team. `canEverywhere` (all teams) is required for `EVENT_LOCK` and
  `ROLES_MANAGE`; `RESPONSES_READ` and `LINEUP_EDIT` work per team (an organizer of team B sees and edits only team B).
- `loadEvent` itself does not drop or add people: the lineup is what the planner plans. `warnings(eventName)` is a
  separate call (lineup people who have not answered, or answered "no").
- Free-text places: a place with the same address and position is reused; the same words at another position get the
  position appended to the (unique) place name.
- Not covered by a test: that the planner snapshot really is consistent while a second connection writes in between
  (it relies on `REPEATABLE READ`, set in `Tx.read`).
- An existing database that was set up by hand with V1 and V2 has no Flyway history: call `Database.baseline(ds, "2")`
  once, then `Database.migrate(ds)`.

### Creating people, events and competitions; geocoding

- `AdministrationRepository` (registration-api, `PostgresAdministrationRepository`) with V4: teams, people, team
  membership (dancer/coach), events, competitions. New permissions `PEOPLE_MANAGE` and `EVENTS_MANAGE`, held by
  `organizer` and `admin`, always for everybody (not per team). Events and competitions have versions.
- A new person only has short name, names and birth date; the rest they enter themselves. V4 makes the legacy
  `person.accommodation` optional for that. People are not deleted (there is nothing in the API for it).
- A new competition can start with the team's members and coaches as lineup (`prefillLineup`). Adding someone to a team
  later does not change lineups that exist.
- Events and competitions that anybody has answered for cannot be deleted; without answers they can, with their lineups.
  The team of a competition cannot be changed (delete and add).
- Short names: one to four letters or digits, unique. Event names and team letters: unique.
- Geocoding: `Geocoder` (common) with the module `nominatim-client` on OpenStreetMap's Nominatim. It follows the usage
  policy of the public server: one request per second, an own User-Agent, results cached in memory, search only on
  demand (never while typing), and `attribution()` ("© OpenStreetMap contributors") has to be shown next to results.
  Settings (via `ConfigurationProvider`): base URL (set your own Nominatim to keep addresses on your servers),
  user agent (for production add a contact), country codes, minimum interval. Addresses are never logged; errors do
  not contain them.
- How the web layer uses it: `Geocoder.search(text)` on submit, show the hits and the attribution, the user picks one,
  the web layer builds `new Place(address, latitude, longitude)` from the hit it holds **on the server** (keep the hits
  in the session; do not trust coordinates sent back by the browser unless they are the user's own choice) and passes
  it to the repositories, which only store it.
- Not done yet: the web UI itself; deleting people; persisting the geocoding cache.
