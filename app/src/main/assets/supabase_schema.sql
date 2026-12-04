-- ============================================================================
-- TMPROCLUBS PLATFORM - SUPABASE POSTGRESQL SCHEMA, STORAGE & RLS POLICIES
-- Non-destructive migration: preserves all existing tables and data.
-- Run in Supabase Dashboard -> SQL Editor (safe to re-run multiple times).
-- ============================================================================

create extension if not exists "pgcrypto";

-- 1. User / Manager Profiles
create table if not exists public.users (
  user_id uuid primary key references auth.users(id) on delete cascade,
  username text not null default '',
  phone text not null default '',
  first_name text not null default '',
  last_name text not null default '',
  display_name text not null,
  email text not null,
  gamertag text not null default '',
  ea_id text not null default '',
  platform text not null default 'PS5',
  contact_handle text,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

alter table public.users add column if not exists first_name text not null default '';
alter table public.users add column if not exists last_name text not null default '';
alter table public.users add column if not exists gamertag text not null default '';
alter table public.users add column if not exists platform text not null default 'PS5';

-- 2. Administrator Registry
create table if not exists public.admins (
  uid uuid primary key references auth.users(id) on delete cascade,
  email text not null,
  added_by uuid not null,
  created_at timestamptz not null default now()
);

-- 3. Platform Events & Competitions (stored in public.seasons for full backwards compatibility)
create table if not exists public.seasons (
  id uuid primary key default gen_random_uuid(),
  name text not null,
  code text not null,
  status text not null default 'REGISTRATION_OPEN',
  registration_start text not null,
  registration_end text not null,
  max_teams integer not null default 16,
  description text,
  visibility text not null default 'PUBLIC',
  created_by uuid not null,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

-- Non-destructive event platform columns on public.seasons
alter table public.seasons add column if not exists event_type text not null default 'LEAGUE';
alter table public.seasons add column if not exists custom_type_label text;
alter table public.seasons add column if not exists cover_image_url text;
alter table public.seasons add column if not exists cover_image_path text;
alter table public.seasons add column if not exists featured_on_home boolean not null default false;
alter table public.seasons add column if not exists display_order integer not null default 0;
alter table public.seasons add column if not exists registration_enabled boolean not null default true;
alter table public.seasons add column if not exists format_label text;
alter table public.seasons add column if not exists platform_requirement text not null default 'CROSSPLAY';
alter table public.seasons add column if not exists min_players integer not null default 5;
alter table public.seasons add column if not exists max_players integer not null default 23;
alter table public.seasons add column if not exists entry_info text;
alter table public.seasons add column if not exists prize_info text;
alter table public.seasons add column if not exists rules_summary text;

-- Allow UPCOMING status in addition to existing statuses
alter table public.seasons drop constraint if exists seasons_status_check;
alter table public.seasons add constraint seasons_status_check check (
  status in ('UPCOMING', 'REGISTRATION_OPEN', 'ACTIVE', 'COMPLETED', 'ARCHIVED')
);

alter table public.seasons drop constraint if exists seasons_event_type_check;
alter table public.seasons add constraint seasons_event_type_check check (
  event_type in ('LEAGUE', 'CUP', 'TOURNAMENT', 'NATIONS_LEAGUE', 'REGISTRATION', 'CUSTOM')
);

-- 4. Event Groups / Divisions
create table if not exists public.groups (
  id uuid primary key default gen_random_uuid(),
  season_id uuid not null references public.seasons(id) on delete cascade,
  name text not null,
  order_index integer not null default 0,
  max_teams integer not null default 8,
  visibility text not null default 'PUBLIC',
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

-- 5. Teams (unique normalized_name per event to prevent duplicates)
create table if not exists public.teams (
  id uuid primary key default gen_random_uuid(),
  season_id uuid not null references public.seasons(id) on delete cascade,
  manager_id uuid not null references auth.users(id) on delete cascade,
  manager_name text not null,
  name text not null,
  short_tag text not null,
  normalized_name text not null,
  logo_base64 text,
  accent_color_hex text not null default '#2563EB',
  club_bio text,
  platform text not null check (platform in ('PS5', 'PS4', 'XBOX', 'PC', 'CROSSPLAY')),
  status text not null default 'PENDING' check (status in ('PENDING', 'APPROVED', 'REJECTED', 'NEEDS_CORRECTION')),
  review_note text,
  group_id uuid references public.groups(id) on delete set null,
  player_count integer not null default 0,
  visibility text not null default 'PUBLIC',
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  unique (season_id, normalized_name)
);

alter table public.teams drop constraint if exists teams_platform_check;
alter table public.teams add constraint teams_platform_check check (
  platform in ('PS5', 'PS4', 'XBOX', 'PC', 'CROSSPLAY')
);

-- 6. Squad Players
create table if not exists public.players (
  id uuid primary key default gen_random_uuid(),
  team_id uuid not null references public.teams(id) on delete cascade,
  season_id uuid not null references public.seasons(id) on delete cascade,
  manager_id uuid not null references auth.users(id) on delete cascade,
  full_name text not null,
  gamertag text not null,
  position text not null check (position in ('GK', 'DEF', 'MID', 'FWD')),
  jersey_number integer not null check (jersey_number between 1 and 99),
  role text not null check (role in ('CAPTAIN', 'VICE_CAPTAIN', 'PLAYER')),
  visibility text not null default 'PUBLIC',
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

-- 7. Official Event Matches
create table if not exists public.matches (
  id uuid primary key default gen_random_uuid(),
  season_id uuid not null references public.seasons(id) on delete cascade,
  group_id uuid not null references public.groups(id) on delete cascade,
  matchweek integer not null default 1,
  home_team_id uuid not null references public.teams(id) on delete cascade,
  home_team_name text not null,
  home_team_tag text not null,
  away_team_id uuid not null references public.teams(id) on delete cascade,
  away_team_name text not null,
  away_team_tag text not null,
  scheduled_date_text text not null,
  scheduled_time_text text not null,
  status text not null default 'SCHEDULED' check (status in ('SCHEDULED', 'LIVE', 'COMPLETED', 'POSTPONED')),
  home_score integer not null default 0,
  away_score integer not null default 0,
  confirmed_by uuid,
  notes text,
  visibility text not null default 'PUBLIC',
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

-- 8. Immutable Official Result Audit Log
create table if not exists public.result_audit_logs (
  id uuid primary key default gen_random_uuid(),
  match_id uuid not null,
  season_id uuid not null,
  match_label text not null,
  previous_home_score integer not null,
  previous_away_score integer not null,
  previous_status text not null,
  new_home_score integer not null,
  new_away_score integer not null,
  new_status text not null,
  changed_by_uid uuid not null,
  changed_by_email text not null,
  reason text,
  created_at timestamptz not null default now()
);

-- 9. Official Platform Announcements & News
create table if not exists public.announcements (
  id uuid primary key default gen_random_uuid(),
  title text not null,
  description text not null,
  category text not null check (category in ('GENERAL', 'TOURNAMENT', 'SCHEDULE', 'RULES', 'URGENT')),
  image_base64 text,
  pinned boolean not null default false,
  season_id uuid,
  author_id uuid not null,
  author_name text not null,
  visibility text not null default 'PUBLIC',
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

-- 10. Per-User In-App Notifications
create table if not exists public.notifications (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  title text not null,
  body text not null,
  type text not null,
  related_id text,
  seen boolean not null default false,
  created_at timestamptz not null default now()
);

alter table public.notifications drop constraint if exists notifications_type_check;
alter table public.notifications add constraint notifications_type_check check (
  type in (
    'NEW_TEAM_REGISTRATION',
    'REGISTRATION_APPROVED',
    'REGISTRATION_REJECTED',
    'CORRECTION_REQUIRED',
    'MATCH_SCHEDULED',
    'MATCH_TIME_CHANGED',
    'RESULT_CONFIRMED',
    'ANNOUNCEMENT'
  )
);

-- 11. Admin-Managed Homepage & Platform Settings
create table if not exists public.platform_settings (
  id text primary key default 'homepage',
  hero_title text not null default 'پلتفرم رسمی TMPROCLUBS',
  hero_subtitle text not null default 'مرکز رسمی مدیریت لیگ‌ها، جام‌ها، تورنمنت‌ها و رقابت‌های باشگاهی پروکلابز',
  banner_notice text,
  hero_image_url text,
  hero_image_path text,
  hero_image_base64 text,
  show_stats_strip boolean not null default true,
  show_active_events_section boolean not null default true,
  show_upcoming_events_section boolean not null default true,
  show_upcoming_matches boolean not null default true,
  show_news_section boolean not null default true,
  featured_event_id uuid references public.seasons(id) on delete set null,
  updated_at timestamptz not null default now()
);

alter table public.platform_settings add column if not exists hero_image_url text;
alter table public.platform_settings add column if not exists hero_image_path text;
alter table public.platform_settings add column if not exists hero_image_base64 text;
alter table public.platform_settings add column if not exists show_active_events_section boolean not null default true;
alter table public.platform_settings add column if not exists show_upcoming_events_section boolean not null default true;

insert into public.platform_settings (id)
values ('homepage')
on conflict (id) do nothing;

-- 12. Player Team Membership Requests
create table if not exists public.team_join_requests (
  id uuid primary key default gen_random_uuid(),
  team_id uuid not null references public.teams(id) on delete cascade,
  team_name text not null default '',
  manager_id uuid not null references auth.users(id) on delete cascade,
  player_user_id uuid not null references auth.users(id) on delete cascade,
  player_name text not null,
  player_gamertag text not null,
  platform text not null default 'PS5',
  preferred_position text not null default 'MID',
  note text not null default '',
  status text not null default 'PENDING' check (status in ('PENDING', 'APPROVED', 'REJECTED')),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

-- 13. Official Club-to-Player Contracts
create table if not exists public.player_contracts (
  id uuid primary key default gen_random_uuid(),
  team_id uuid not null references public.teams(id) on delete cascade,
  team_name text not null,
  manager_id uuid not null references auth.users(id) on delete cascade,
  manager_name text not null default '',
  player_user_id text not null default '',
  player_name text not null,
  player_gamertag text not null,
  platform text not null default 'PS5',
  position text not null default 'MID',
  duration text not null,
  terms text not null,
  description text not null default '',
  status text not null default 'PENDING' check (status in ('PENDING', 'ACCEPTED', 'REJECTED')),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

-- 14. Direct Club Manager <-> Player Messages
create table if not exists public.team_messages (
  id uuid primary key default gen_random_uuid(),
  team_id uuid not null references public.teams(id) on delete cascade,
  team_name text not null default '',
  sender_user_id uuid not null references auth.users(id) on delete cascade,
  sender_name text not null,
  receiver_user_id text not null,
  receiver_name text not null default '',
  player_user_id text not null default '',
  player_name text not null default '',
  player_gamertag text not null default '',
  message text not null,
  created_at timestamptz not null default now()
);

-- Bootstrap Admin registration (ensures primary admin account is always present in public.admins)
insert into public.admins (uid, email, added_by)
select
  u.id,
  coalesce(u.email, 'amir.a132ac@gmail.com'),
  u.id
from auth.users u
where lower(coalesce(u.email, '')) in ('amir.a132ac@gmail.com', 'admin@tmproclubs.ir')
   or lower(coalesce(u.raw_user_meta_data ->> 'username', '')) = 'admin'
on conflict (uid) do nothing;

-- Helper: auto-update updated_at column
create or replace function public.set_updated_at()
returns trigger
language plpgsql
as $$
begin
  new.updated_at = now();
  return new;
end;
$$;

drop trigger if exists trg_users_updated_at on public.users;
create trigger trg_users_updated_at before update on public.users for each row execute function public.set_updated_at();

drop trigger if exists trg_seasons_updated_at on public.seasons;
create trigger trg_seasons_updated_at before update on public.seasons for each row execute function public.set_updated_at();

drop trigger if exists trg_groups_updated_at on public.groups;
create trigger trg_groups_updated_at before update on public.groups for each row execute function public.set_updated_at();

drop trigger if exists trg_teams_updated_at on public.teams;
create trigger trg_teams_updated_at before update on public.teams for each row execute function public.set_updated_at();

drop trigger if exists trg_players_updated_at on public.players;
create trigger trg_players_updated_at before update on public.players for each row execute function public.set_updated_at();

drop trigger if exists trg_matches_updated_at on public.matches;
create trigger trg_matches_updated_at before update on public.matches for each row execute function public.set_updated_at();

drop trigger if exists trg_announcements_updated_at on public.announcements;
create trigger trg_announcements_updated_at before update on public.announcements for each row execute function public.set_updated_at();

drop trigger if exists trg_platform_settings_updated_at on public.platform_settings;
create trigger trg_platform_settings_updated_at before update on public.platform_settings for each row execute function public.set_updated_at();

-- Helper function checking if current user is an administrator
create or replace function public.is_admin()
returns boolean
language sql
security definer
stable
as $$
  select
    auth.uid() is not null and (
      lower(coalesce(auth.jwt() ->> 'email', '')) in ('amir.a132ac@gmail.com', 'admin@tmproclubs.ir')
      or lower(coalesce(auth.jwt() -> 'user_metadata' ->> 'username', '')) = 'admin'
      or exists (
        select 1 from auth.users u
        where u.id = auth.uid()
          and (
            lower(coalesce(u.email, '')) in ('amir.a132ac@gmail.com', 'admin@tmproclubs.ir')
            or lower(coalesce(u.raw_user_meta_data ->> 'username', '')) = 'admin'
          )
      )
      or exists (select 1 from public.admins where uid = auth.uid())
    );
$$;

-- Trigger: Automatically notify all admins whenever a manager registers or resubmits a team
create or replace function public.notify_admins_on_team_registration()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
  admin_uid uuid;
begin
  if (tg_op = 'INSERT' and new.status = 'PENDING')
     or (tg_op = 'UPDATE' and old.status is distinct from new.status and new.status = 'PENDING') then
    for admin_uid in (
      select u.id from auth.users u
      where lower(coalesce(u.email, '')) in ('amir.a132ac@gmail.com', 'admin@tmproclubs.ir')
         or lower(coalesce(u.raw_user_meta_data ->> 'username', '')) = 'admin'
      union
      select a.uid from public.admins a
    ) loop
      insert into public.notifications (user_id, title, body, type, related_id, seen)
      values (
        admin_uid,
        'درخواست ثبت تیم جدید: ' || new.name,
        'مدیر تیم ' || new.manager_name || ' درخواست ثبت باشگاه [' || new.short_tag || '] را ارسال کرد و در انتظار تأیید شماست.',
        'NEW_TEAM_REGISTRATION',
        new.id::text,
        false
      );
    end loop;
  end if;
  return new;
end;
$$;

drop trigger if exists trg_notify_admins_on_team_registration on public.teams;
create trigger trg_notify_admins_on_team_registration
after insert or update on public.teams
for each row execute function public.notify_admins_on_team_registration();

-- Grant schema and table permissions for PostgREST roles
grant usage on schema public to anon, authenticated;
grant select, insert, update, delete on all tables in schema public to authenticated;
grant select on all tables in schema public to anon;
grant usage, select on all sequences in schema public to authenticated;

-- Enable RLS across all tables
alter table public.users enable row level security;
alter table public.admins enable row level security;
alter table public.seasons enable row level security;
alter table public.groups enable row level security;
alter table public.teams enable row level security;
alter table public.players enable row level security;
alter table public.matches enable row level security;
alter table public.result_audit_logs enable row level security;
alter table public.announcements enable row level security;
alter table public.notifications enable row level security;
alter table public.platform_settings enable row level security;

-- Drop & recreate RLS Policies cleanly
drop policy if exists "Users view own profile or admin" on public.users;
drop policy if exists "Users readable by authenticated" on public.users;
drop policy if exists "Users insert own profile" on public.users;
drop policy if exists "Users update own profile" on public.users;
create policy "Users readable by authenticated" on public.users for select using (auth.uid() is not null);
create policy "Users insert own profile" on public.users for insert with check (auth.uid() = user_id);
create policy "Users update own profile" on public.users for update using (auth.uid() = user_id);

drop policy if exists "Admins readable by authenticated" on public.admins;
drop policy if exists "Admins managed by admin" on public.admins;
create policy "Admins readable by authenticated" on public.admins for select using (auth.uid() is not null);
create policy "Admins managed by admin" on public.admins for all using (public.is_admin());

drop policy if exists "Seasons readable by authenticated" on public.seasons;
drop policy if exists "Seasons insert by admin" on public.seasons;
drop policy if exists "Seasons update by admin" on public.seasons;
drop policy if exists "Seasons delete by admin" on public.seasons;
create policy "Seasons readable by authenticated" on public.seasons for select using (auth.uid() is not null);
create policy "Seasons insert by admin" on public.seasons for insert with check (public.is_admin());
create policy "Seasons update by admin" on public.seasons for update using (public.is_admin());
create policy "Seasons delete by admin" on public.seasons for delete using (public.is_admin());

drop policy if exists "Groups readable by authenticated" on public.groups;
drop policy if exists "Groups managed by admin" on public.groups;
create policy "Groups readable by authenticated" on public.groups for select using (auth.uid() is not null);
create policy "Groups managed by admin" on public.groups for all using (public.is_admin());

drop policy if exists "Teams readable if approved or owner or admin" on public.teams;
drop policy if exists "Managers create own pending team" on public.teams;
drop policy if exists "Managers update own team or admin" on public.teams;
drop policy if exists "Managers delete own pending/rejected team or admin" on public.teams;
create policy "Teams readable if approved or owner or admin" on public.teams for select using (
  auth.uid() is not null and (status = 'APPROVED' or manager_id = auth.uid() or public.is_admin())
);
create policy "Managers create own pending team" on public.teams for insert with check (
  auth.uid() = manager_id and status = 'PENDING'
);
create policy "Managers update own team or admin" on public.teams for update using (
  auth.uid() = manager_id or public.is_admin()
);
create policy "Managers delete own pending/rejected team or admin" on public.teams for delete using (
  public.is_admin() or (auth.uid() = manager_id and status in ('PENDING', 'REJECTED'))
);

drop policy if exists "Players readable by authenticated" on public.players;
drop policy if exists "Managers insert own team players or admin" on public.players;
drop policy if exists "Managers update own team players or admin" on public.players;
drop policy if exists "Managers delete own team players or admin" on public.players;
create policy "Players readable by authenticated" on public.players for select using (auth.uid() is not null);
create policy "Managers insert own team players or admin" on public.players for insert with check (
  auth.uid() = manager_id or public.is_admin()
);
create policy "Managers update own team players or admin" on public.players for update using (
  auth.uid() = manager_id or public.is_admin()
);
create policy "Managers delete own team players or admin" on public.players for delete using (
  auth.uid() = manager_id or public.is_admin()
);

drop policy if exists "Matches readable by authenticated" on public.matches;
drop policy if exists "Matches managed by admin" on public.matches;
create policy "Matches readable by authenticated" on public.matches for select using (auth.uid() is not null);
create policy "Matches managed by admin" on public.matches for all using (public.is_admin());

drop policy if exists "Audit logs readable by admin" on public.result_audit_logs;
drop policy if exists "Audit logs insert by admin" on public.result_audit_logs;
create policy "Audit logs readable by admin" on public.result_audit_logs for select using (public.is_admin());
create policy "Audit logs insert by admin" on public.result_audit_logs for insert with check (public.is_admin());

drop policy if exists "Announcements readable by authenticated" on public.announcements;
drop policy if exists "Announcements managed by admin" on public.announcements;
create policy "Announcements readable by authenticated" on public.announcements for select using (auth.uid() is not null);
create policy "Announcements managed by admin" on public.announcements for all using (public.is_admin());

drop policy if exists "Notifications readable by owner" on public.notifications;
drop policy if exists "Notifications insert by admin" on public.notifications;
drop policy if exists "Notifications update seen by owner" on public.notifications;
create policy "Notifications readable by owner" on public.notifications for select using (auth.uid() = user_id);
create policy "Notifications insert by admin" on public.notifications for insert with check (public.is_admin());
create policy "Notifications update seen by owner" on public.notifications for update using (auth.uid() = user_id);

drop policy if exists "Platform settings readable by authenticated" on public.platform_settings;
drop policy if exists "Platform settings managed by admin" on public.platform_settings;
create policy "Platform settings readable by authenticated" on public.platform_settings for select using (auth.uid() is not null);
create policy "Platform settings managed by admin" on public.platform_settings for all using (public.is_admin());

alter table public.team_join_requests enable row level security;
alter table public.player_contracts enable row level security;
alter table public.team_messages enable row level security;

drop policy if exists "Join requests readable by authenticated" on public.team_join_requests;
drop policy if exists "Join requests insert by authenticated" on public.team_join_requests;
drop policy if exists "Join requests update by manager or player" on public.team_join_requests;
create policy "Join requests readable by authenticated" on public.team_join_requests for select using (auth.uid() is not null);
create policy "Join requests insert by authenticated" on public.team_join_requests for insert with check (auth.uid() = player_user_id);
create policy "Join requests update by manager or player" on public.team_join_requests for update using (
  auth.uid() = manager_id or auth.uid() = player_user_id or public.is_admin()
);

drop policy if exists "Contracts readable by authenticated" on public.player_contracts;
drop policy if exists "Contracts insert by manager" on public.player_contracts;
drop policy if exists "Contracts update by player or manager" on public.player_contracts;
create policy "Contracts readable by authenticated" on public.player_contracts for select using (auth.uid() is not null);
create policy "Contracts insert by manager" on public.player_contracts for insert with check (auth.uid() = manager_id or public.is_admin());
create policy "Contracts update by player or manager" on public.player_contracts for update using (auth.uid() is not null);

drop policy if exists "Team messages readable by authenticated" on public.team_messages;
drop policy if exists "Team messages insert by authenticated" on public.team_messages;
create policy "Team messages readable by authenticated" on public.team_messages for select using (auth.uid() is not null);
create policy "Team messages insert by authenticated" on public.team_messages for insert with check (auth.uid() = sender_user_id);

-- ============================================================================
-- SUPABASE STORAGE: Event Cover Images Bucket (event-covers)
-- ============================================================================
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values (
  'event-covers',
  'event-covers',
  true,
  5242880,
  array['image/jpeg', 'image/png', 'image/webp']
)
on conflict (id) do update set
  public = true,
  file_size_limit = 5242880,
  allowed_mime_types = array['image/jpeg', 'image/png', 'image/webp'];

drop policy if exists "Public read event covers" on storage.objects;
drop policy if exists "Admins upload event covers" on storage.objects;
drop policy if exists "Admins update event covers" on storage.objects;
drop policy if exists "Admins delete event covers" on storage.objects;

create policy "Public read event covers"
on storage.objects for select
using (bucket_id = 'event-covers');

create policy "Admins upload event covers"
on storage.objects for insert
with check (bucket_id = 'event-covers' and public.is_admin());

create policy "Admins update event covers"
on storage.objects for update
using (bucket_id = 'event-covers' and public.is_admin());

create policy "Admins delete event covers"
on storage.objects for delete
using (bucket_id = 'event-covers' and public.is_admin());

-- Force PostgREST to immediately reload schema cache so all tables and columns are active right away
notify pgrst, 'reload schema';
