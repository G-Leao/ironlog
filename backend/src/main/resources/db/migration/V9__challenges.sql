create table challenge (
  id uuid primary key,
  user_id uuid not null references app_user(id) on delete cascade,
  name varchar(100) not null,
  description varchar(500) not null default '',
  origin varchar(10) not null check (origin in ('PERSONAL','SYSTEM')),
  metric varchar(20) not null check (metric in ('RUN_DISTANCE','SESSIONS','EXERCISE_REPS')),
  subject varchar(80),
  target bigint not null check (target > 0),
  unit varchar(10) not null,
  starts_at date not null,
  ends_at date not null check (ends_at >= starts_at),
  difficulty varchar(10) not null,
  requested_difficulty varchar(10) not null,
  xp_reward integer not null,
  status varchar(10) not null check (status in ('ACTIVE','COMPLETED','FAILED','CANCELLED')),
  completed_at timestamptz,
  created_at timestamptz not null default now()
);
create index challenge_user on challenge (user_id, status);
