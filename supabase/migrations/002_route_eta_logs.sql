create table if not exists public.route_eta_logs (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references public.users(id) on delete cascade,
  destination_name text not null,
  start_lat double precision not null,
  start_lng double precision not null,
  end_lat double precision not null,
  end_lng double precision not null,
  distance_km double precision,
  eta_minutes integer,
  source text not null default 'openrouteservice',
  status text not null check (status in ('calculated', 'failed')),
  error_message text,
  created_at timestamptz not null default now()
);

create index if not exists route_eta_logs_user_created_idx
  on public.route_eta_logs(user_id, created_at desc);

alter table public.route_eta_logs enable row level security;

drop policy if exists route_eta_owner on public.route_eta_logs;
create policy route_eta_owner on public.route_eta_logs
  for all to authenticated
  using ((select auth.uid()) = user_id)
  with check ((select auth.uid()) = user_id);

revoke all on public.route_eta_logs from anon;
grant select, insert on public.route_eta_logs to authenticated;
