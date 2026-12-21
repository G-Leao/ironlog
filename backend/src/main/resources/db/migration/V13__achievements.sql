create table user_achievement (
  user_id uuid not null references app_user(id) on delete cascade,
  code varchar(30) not null,
  earned_at timestamptz not null default now(),
  primary key (user_id, code)
);
