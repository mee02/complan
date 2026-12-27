-- V3: what the web UI needs: versions for optimistic locking, answers with a state, per-competition availability,
-- registration deadline and plan lock, free addresses, and role based access control. Additive; no data is lost.

----------------------------------------------------------------------------------------------------
-- 1. Personal data
----------------------------------------------------------------------------------------------------
ALTER TABLE public.person
    ADD COLUMN version integer NOT NULL DEFAULT 0,
    ADD COLUMN updated_at timestamptz NOT NULL DEFAULT now(),
    ADD COLUMN updated_by bigint REFERENCES public.person (id),
    ADD COLUMN home_address text,
    ADD CONSTRAINT person_home_address_needs_home CHECK (home_address IS NULL OR home_lat IS NOT NULL);

ALTER TABLE public.car
    ADD COLUMN version integer NOT NULL DEFAULT 0,
    ADD COLUMN updated_at timestamptz NOT NULL DEFAULT now();

ALTER TABLE public.place ADD COLUMN address text;

----------------------------------------------------------------------------------------------------
-- 2. Events and answers
----------------------------------------------------------------------------------------------------
ALTER TABLE public.event
    ADD COLUMN registration_deadline timestamptz,                   -- NULL: no deadline
    ADD COLUMN plan_locked boolean NOT NULL DEFAULT false;

-- a row means: the person has answered for this event
ALTER TABLE public.participation
    ADD COLUMN answered_at timestamptz NOT NULL DEFAULT now(),
    ADD COLUMN version integer NOT NULL DEFAULT 0,
    ADD COLUMN comment text;

CREATE TYPE public.availability AS ENUM ('yes', 'maybe', 'no');

CREATE TABLE public.competition_availability (
    competition bigint NOT NULL REFERENCES public.competition (id),
    person bigint NOT NULL REFERENCES public.person (id),
    answer public.availability NOT NULL,
    comment text,
    answered_at timestamptz NOT NULL DEFAULT now(),
    version integer NOT NULL DEFAULT 0,
    PRIMARY KEY (competition, person)
);

-- competition_person is the lineup the organizers decided; it is what the planner reads
ALTER TABLE public.competition_person
    ADD COLUMN nominated_by bigint REFERENCES public.person (id),
    ADD COLUMN nominated_at timestamptz NOT NULL DEFAULT now();

----------------------------------------------------------------------------------------------------
-- 3. Roles. Roles are data; the permissions are the constants of the Permission enum in registration-api.
----------------------------------------------------------------------------------------------------
CREATE TABLE public.role (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name character varying NOT NULL UNIQUE
);

CREATE TABLE public.role_permission (
    role bigint NOT NULL REFERENCES public.role (id) ON DELETE CASCADE,
    permission character varying NOT NULL CONSTRAINT role_permission_known CHECK (permission IN (
        'PROFILE_READ_BASIC', 'PROFILE_READ_DIET', 'PROFILE_READ_BIRTH_DATE', 'PROFILE_READ_LICENSE',
        'PROFILE_READ_HOME', 'PROFILE_READ_CARS', 'RESPONSES_READ', 'LINEUP_EDIT', 'EVENT_LOCK', 'ROLES_MANAGE')),
    PRIMARY KEY (role, permission)
);

CREATE TABLE public.person_role (
    person bigint NOT NULL REFERENCES public.person (id),
    role bigint NOT NULL REFERENCES public.role (id) ON DELETE CASCADE,
    team smallint REFERENCES public.team (id),                      -- NULL: applies to everybody, else to this team only
    CONSTRAINT person_role_unique UNIQUE NULLS NOT DISTINCT (person, role, team)
);

INSERT INTO public.role (name) VALUES ('coach'), ('organizer'), ('admin');

INSERT INTO public.role_permission (role, permission)
SELECT r.id, p.permission FROM public.role r JOIN (VALUES
    ('coach', 'PROFILE_READ_BASIC'), ('coach', 'PROFILE_READ_DIET'), ('coach', 'PROFILE_READ_CARS'),
    ('organizer', 'PROFILE_READ_BASIC'), ('organizer', 'PROFILE_READ_LICENSE'), ('organizer', 'PROFILE_READ_CARS'),
    ('organizer', 'RESPONSES_READ'), ('organizer', 'LINEUP_EDIT'), ('organizer', 'EVENT_LOCK'),
    ('admin', 'PROFILE_READ_BASIC'), ('admin', 'PROFILE_READ_DIET'), ('admin', 'PROFILE_READ_BIRTH_DATE'),
    ('admin', 'PROFILE_READ_LICENSE'), ('admin', 'PROFILE_READ_HOME'), ('admin', 'PROFILE_READ_CARS'),
    ('admin', 'RESPONSES_READ'), ('admin', 'LINEUP_EDIT'), ('admin', 'EVENT_LOCK'), ('admin', 'ROLES_MANAGE')
) AS p (role, permission) ON p.role = r.name;
