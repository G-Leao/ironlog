create table mission (
  id uuid primary key,
  user_id uuid not null references app_user(id) on delete cascade,
  title varchar(100) not null,
  description varchar(500) not null default '',
  category varchar(20) not null,
  origin varchar(10) not null check (origin in ('PERSONAL','SYSTEM')),
  difficulty varchar(10) not null,
  planned_date date not null,
  due_date date not null check (due_date >= planned_date),
  status varchar(12) not null check (status in ('PENDING','IN_PROGRESS','COMPLETED','MISSED','CANCELLED')),
  xp_awarded integer not null default 0,
  planned_at timestamptz not null default now(),
  completed_at timestamptz
);
create index mission_user on mission (user_id, planned_date);
create table mission_history (
  id bigint generated always as identity primary key,
  mission_id uuid not null references mission(id) on delete cascade,
  change varchar(20) not null,
  old_value text,
  new_value text,
  at timestamptz not null default now()
);
