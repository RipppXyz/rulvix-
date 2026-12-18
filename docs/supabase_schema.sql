-- Rulvix cloud sync schema (Supabase). Run once in SQL Editor.
create table if not exists public.user_accounts (
  user_id uuid primary key references auth.users(id) on delete cascade,
  email text, display_name text, avatar_url text,
  active_profile_id text not null default 'default_user',
  client_updated_at_ms bigint not null default 0,
  updated_at timestamptz not null default now()
);
create table if not exists public.profiles (
  user_id uuid not null references auth.users(id) on delete cascade,
  profile_id text not null,
  name text not null,
  profile_type text not null default 'STANDARD',
  avatar_id text not null default 'default1',
  custom_avatar_url text, pin_hash text, pin_salt text,
  is_deleted boolean not null default false,
  client_updated_at_ms bigint not null default 0,
  equipped_cosmetics jsonb not null default '{}'::jsonb,
  updated_at timestamptz not null default now(),
  primary key (user_id, profile_id)
);
create table if not exists public.user_settings (
  user_id uuid primary key references auth.users(id) on delete cascade,
  settings_json jsonb not null default '{}'::jsonb,
  schema_version int not null default 1,
  updated_at timestamptz not null default now()
);
create table if not exists public.playback_history (
  user_id uuid not null references auth.users(id) on delete cascade,
  profile_id text not null default 'default_user',
  provider text not null default 'default',
  media_id text not null,
  title text not null, episode_title text,
  season_number int, episode_number int,
  poster_url text, backdrop_url text,
  current_position_ms bigint not null default 0,
  duration_ms bigint not null default 0,
  is_completed boolean not null default false,
  is_dismissed boolean not null default false,
  is_deleted boolean not null default false,
  media_type text not null default 'MOVIE',
  episode_data text,
  last_watched_timestamp bigint not null default 0,
  updated_at timestamptz not null default now(),
  primary key (user_id, profile_id, provider, media_id)
);
create table if not exists public.watchlist (
  user_id uuid not null references auth.users(id) on delete cascade,
  profile_id text not null default 'default_user',
  media_id text not null,
  title text not null, poster_url text, backdrop_url text,
  media_type text not null default 'MOVIE',
  rating double precision, release_year int,
  status text not null default 'TO_BE_WATCHED',
  is_deleted boolean not null default false,
  added_timestamp bigint not null default 0,
  client_updated_at_ms bigint not null default 0,
  updated_at timestamptz not null default now(),
  primary key (user_id, profile_id, media_id)
);
create table if not exists public.user_playlists (
  user_id uuid not null references auth.users(id) on delete cascade,
  profile_id text not null default 'default_user',
  playlist_id text not null,
  title text not null,
  is_system boolean not null default false,
  items_json jsonb not null default '[]'::jsonb,
  created_at_ms bigint not null default 0,
  last_played_at_ms bigint not null default 0,
  is_deleted boolean not null default false,
  client_updated_at_ms bigint not null default 0,
  updated_at timestamptz not null default now(),
  primary key (user_id, profile_id, playlist_id)
);
create table if not exists public.user_addons (
  user_id uuid not null references auth.users(id) on delete cascade,
  manifest_url text not null,
  addon_type text not null default 'stremio',
  name text,
  is_deleted boolean not null default false,
  client_updated_at_ms bigint not null default 0,
  updated_at timestamptz not null default now(),
  primary key (user_id, manifest_url)
);

create or replace function public.touch_updated_at() returns trigger
language plpgsql as $$ begin new.updated_at = now(); return new; end $$;

do $$
declare t text;
begin
  foreach t in array array['user_accounts','profiles','user_settings','playback_history','watchlist','user_playlists','user_addons'] loop
    execute format('drop trigger if exists trg_touch on public.%I', t);
    execute format('create trigger trg_touch before insert or update on public.%I for each row execute function public.touch_updated_at()', t);
    execute format('alter table public.%I enable row level security', t);
    execute format('drop policy if exists own_rows on public.%I', t);
    execute format('create policy own_rows on public.%I for all to authenticated using (auth.uid() = user_id) with check (auth.uid() = user_id)', t);
  end loop;
end $$;

create or replace function public.merge_user_settings(p_incoming_settings jsonb)
returns void language plpgsql as $$
declare uid uuid := auth.uid();
begin
  if uid is null then raise exception 'not authenticated'; end if;
  insert into public.user_settings(user_id) values (uid) on conflict (user_id) do nothing;
  update public.user_settings s set settings_json = (
    select coalesce(jsonb_object_agg(m.k, m.v), '{}'::jsonb) from (
      select coalesce(i.key, e.key) as k,
        case when i.key is null then e.value
             when e.key is null then i.value
             when coalesce((i.value->>'ts')::bigint, 0) >= coalesce((e.value->>'ts')::bigint, 0) then i.value
             else e.value end as v
      from jsonb_each(s.settings_json) e
      full join jsonb_each(p_incoming_settings) i on i.key = e.key
    ) m
  ) where s.user_id = uid;
end $$;
