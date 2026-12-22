-- Pixelgram (Instagram im Handy): Tabellen für den HandyMod-Relay.
-- Einmal in Supabase ausführen: Projekt öffnen → SQL Editor → New query → alles einfügen → Run.
-- Row Level Security ist an und es gibt absichtlich KEINE Regeln: Nur der Relay mit dem Secret-Key kommt dran,
-- der öffentliche Schlüssel (anon/publishable) kann nichts lesen oder schreiben.

create table if not exists pg_profile (
    uuid         text primary key,
    name         text not null,
    skin         text,
    beschreibung text not null default ''
);

create table if not exists pg_posts (
    id   text primary key,
    uuid text not null,
    name text not null,
    zeit bigint not null,
    text text
);
create index if not exists pg_posts_zeit on pg_posts (zeit desc);

create table if not exists pg_likes (
    post text not null references pg_posts (id) on delete cascade,
    uuid text not null,
    primary key (post, uuid)
);

create table if not exists pg_kommentare (
    id   text primary key,
    post text not null references pg_posts (id) on delete cascade,
    uuid text not null,
    name text not null,
    text text not null,
    zeit bigint not null
);
create index if not exists pg_kommentare_post on pg_kommentare (post);

create table if not exists pg_meldungen (
    post text not null references pg_posts (id) on delete cascade,
    uuid text not null,
    zeit bigint not null,
    primary key (post, uuid)
);

alter table pg_profile    enable row level security;
alter table pg_posts      enable row level security;
alter table pg_likes      enable row level security;
alter table pg_kommentare enable row level security;
alter table pg_meldungen  enable row level security;

-- Neue Supabase-Projekte geben Tabellen nicht mehr von selbst für die API frei: Zugriff nur für den Relay (Secret-Key).
grant select, insert, update, delete on pg_profile, pg_posts, pg_likes, pg_kommentare, pg_meldungen to service_role;

-- Privater Speicher für die Fotos (legt der Relay sonst beim Start selbst an)
insert into storage.buckets (id, name, public) values ('pixelgram', 'pixelgram', false)
on conflict (id) do nothing;
