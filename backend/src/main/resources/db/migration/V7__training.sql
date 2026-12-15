create table training_session (
  id uuid primary key,
  user_id uuid not null references app_user(id) on delete cascade,
  modality varchar(20) not null check (modality in ('CALISTHENICS','STRENGTH','RUNNING','JUDO','MOBILITY','CUSTOM')),
  performed_at timestamptz not null,
  registered_at timestamptz not null default now(),
  duration_s integer not null check (duration_s > 0),
  distance_m integer check (distance_m > 0),
  judo_type varchar(12),
  techniques varchar(300),
  randori_rounds smallint check (randori_rounds >= 0),
  notes varchar(500) not null default '',
  xp_awarded integer not null default 0,
  voided_at timestamptz
);
create index training_user_time on training_session (user_id, performed_at desc);
create table exercise_set (
  id bigint generated always as identity primary key,
  session_id uuid not null references training_session(id) on delete cascade,
  position smallint not null,
  exercise varchar(80) not null,
  reps integer check (reps > 0),
  load_kg numeric(6,2) check (load_kg >= 0),
  duration_s integer check (duration_s > 0)
);
create table mission_completion (
  mission_id uuid primary key references mission(id) on delete cascade,
  session_id uuid not null unique references training_session(id) on delete cascade
);
