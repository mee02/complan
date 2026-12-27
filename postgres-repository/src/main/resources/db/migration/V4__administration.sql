-- V4: creating and changing people, events and competitions.

-- versions for optimistic locking
ALTER TABLE public.event ADD COLUMN version integer NOT NULL DEFAULT 0;
ALTER TABLE public.competition ADD COLUMN version integer NOT NULL DEFAULT 0;

-- the accommodation is a legacy field that nothing in the planner reads; a new person does not have one yet
ALTER TABLE public.person ALTER COLUMN accommodation DROP NOT NULL;

-- two more permissions
ALTER TABLE public.role_permission DROP CONSTRAINT role_permission_known;
ALTER TABLE public.role_permission ADD CONSTRAINT role_permission_known CHECK (permission IN (
    'PROFILE_READ_BASIC', 'PROFILE_READ_DIET', 'PROFILE_READ_BIRTH_DATE', 'PROFILE_READ_LICENSE',
    'PROFILE_READ_HOME', 'PROFILE_READ_CARS', 'RESPONSES_READ', 'LINEUP_EDIT', 'EVENT_LOCK', 'ROLES_MANAGE',
    'PEOPLE_MANAGE', 'EVENTS_MANAGE'));

INSERT INTO public.role_permission (role, permission)
SELECT r.id, p.permission FROM public.role r JOIN (VALUES
    ('organizer', 'PEOPLE_MANAGE'), ('organizer', 'EVENTS_MANAGE'),
    ('admin', 'PEOPLE_MANAGE'), ('admin', 'EVENTS_MANAGE')
) AS p (role, permission) ON p.role = r.name;
