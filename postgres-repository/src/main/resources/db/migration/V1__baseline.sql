-- Baseline: the schema as it was when the Postgres repository was started (German names).
-- Created from a pg_dump; psql meta-commands and session settings removed so that it also runs through JDBC.

CREATE TYPE public.antrieb AS ENUM (
    'elektro',
    'verbrenner'
);

CREATE TYPE public.liga AS ENUM (
    'LL',
    'OL',
    'RL',
    '2BL',
    '1BL'
);

CREATE TABLE public.auto (
    id bigint NOT NULL,
    besitzer bigint NOT NULL,
    sitze smallint NOT NULL,
    antrieb public.antrieb NOT NULL,
    fabrikat character varying NOT NULL,
    prio smallint NOT NULL,
    CONSTRAINT sitze_positiv CHECK ((sitze > 0))
);

ALTER TABLE public.auto ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.auto_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);

CREATE TABLE public.ernaehrung (
    id bigint NOT NULL,
    beschreibung character varying NOT NULL
);

ALTER TABLE public.ernaehrung ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.ernaehrung_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);

CREATE TABLE public.mitglied (
    id bigint NOT NULL,
    person bigint NOT NULL,
    team smallint NOT NULL
);

ALTER TABLE public.mitglied ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.mitglied_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);

CREATE TABLE public.paar (
    id bigint NOT NULL,
    person_1 bigint NOT NULL,
    person_2 bigint NOT NULL,
    CONSTRAINT paar_not_one CHECK ((person_1 <> person_2))
);

ALTER TABLE public.paar ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.paar_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);

CREATE TABLE public.person (
    id bigint NOT NULL,
    kurzname character(4) NOT NULL,
    vorname character varying NOT NULL,
    nachname character varying NOT NULL,
    geburtsdatum date NOT NULL,
    unterbringung bigint NOT NULL
);

CREATE TABLE public.person_ernaehrung (
    person_id bigint NOT NULL,
    ernaehrung_id bigint NOT NULL
);

ALTER TABLE public.person ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.person_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);

CREATE TABLE public.team (
    id smallint NOT NULL,
    buchstabe character(1) NOT NULL,
    liga public.liga NOT NULL
);

ALTER TABLE public.team ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.team_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);

CREATE TABLE public.trainer (
    id bigint NOT NULL,
    person bigint NOT NULL,
    team smallint NOT NULL
);

ALTER TABLE public.trainer ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.trainer_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);

CREATE TABLE public.unterbringung (
    id bigint NOT NULL,
    beschreibung character varying NOT NULL
);

ALTER TABLE public.unterbringung ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.unterbringung_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);

ALTER TABLE ONLY public.auto ADD CONSTRAINT auto_pkey PRIMARY KEY (id);
ALTER TABLE ONLY public.person_ernaehrung ADD CONSTRAINT comb_unique UNIQUE (person_id, ernaehrung_id);
ALTER TABLE ONLY public.ernaehrung ADD CONSTRAINT ernaehrung_pkey PRIMARY KEY (id);
ALTER TABLE ONLY public.mitglied ADD CONSTRAINT mitglied_pkey PRIMARY KEY (id);
ALTER TABLE ONLY public.paar ADD CONSTRAINT paar_person_1 UNIQUE (person_1);
ALTER TABLE ONLY public.paar ADD CONSTRAINT paar_person_2 UNIQUE (person_2);
ALTER TABLE ONLY public.paar ADD CONSTRAINT paar_pkey PRIMARY KEY (id);
ALTER TABLE ONLY public.person ADD CONSTRAINT person_kurzname_key UNIQUE (kurzname);
ALTER TABLE ONLY public.person ADD CONSTRAINT person_pkey PRIMARY KEY (id);
ALTER TABLE ONLY public.team ADD CONSTRAINT team_buchstabe_key UNIQUE (buchstabe);
ALTER TABLE ONLY public.team ADD CONSTRAINT team_pkey PRIMARY KEY (id);
ALTER TABLE ONLY public.trainer ADD CONSTRAINT trainer_pkey PRIMARY KEY (id);
ALTER TABLE ONLY public.unterbringung ADD CONSTRAINT unterbringung_pkey PRIMARY KEY (id);

CREATE VIEW public.ernaehrungs_zahlen AS
 SELECT count(*) AS anzahl,
    ernaehrung.beschreibung AS ernaehrung
   FROM (public.person_ernaehrung
     JOIN public.ernaehrung ON ((person_ernaehrung.ernaehrung_id = ernaehrung.id)))
  GROUP BY ernaehrung.id
  ORDER BY (count(*)) DESC;

ALTER TABLE ONLY public.auto ADD CONSTRAINT auto_besitzer_fkey FOREIGN KEY (besitzer) REFERENCES public.person(id);
ALTER TABLE ONLY public.mitglied ADD CONSTRAINT mitglied_person_fkey FOREIGN KEY (person) REFERENCES public.person(id);
ALTER TABLE ONLY public.mitglied ADD CONSTRAINT mitglied_team_fkey FOREIGN KEY (team) REFERENCES public.team(id);
ALTER TABLE ONLY public.paar ADD CONSTRAINT paar_person_1_fkey FOREIGN KEY (person_1) REFERENCES public.person(id);
ALTER TABLE ONLY public.paar ADD CONSTRAINT paar_person_2_fkey FOREIGN KEY (person_2) REFERENCES public.person(id);
ALTER TABLE ONLY public.person_ernaehrung ADD CONSTRAINT person_ernaehrung_ernaehrung_id_fkey FOREIGN KEY (ernaehrung_id) REFERENCES public.ernaehrung(id);
ALTER TABLE ONLY public.person_ernaehrung ADD CONSTRAINT person_ernaehrung_person_id_fkey FOREIGN KEY (person_id) REFERENCES public.person(id);
ALTER TABLE ONLY public.person ADD CONSTRAINT person_unterbringung_fkey FOREIGN KEY (unterbringung) REFERENCES public.unterbringung(id);
ALTER TABLE ONLY public.trainer ADD CONSTRAINT trainer_person_fkey FOREIGN KEY (person) REFERENCES public.person(id);
ALTER TABLE ONLY public.trainer ADD CONSTRAINT trainer_team_fkey FOREIGN KEY (team) REFERENCES public.team(id);
