create table availability (
  user_id uuid not null references app_user(id) on delete cascade,
  valid_from date not null,
  weekday smallint not null check (weekday between 1 and 7),
  kind varchar(10) not null check (kind in ('TRAINING','REST','UNPLANNED')),
  activities varchar(200) not null default '',
  primary key (user_id, valid_from, weekday)
);
