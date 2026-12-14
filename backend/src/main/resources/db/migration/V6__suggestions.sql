create table suggestion_dismissal (
  user_id uuid not null references app_user(id) on delete cascade,
  planned_date date not null,
  category varchar(20) not null,
  primary key (user_id, planned_date, category)
);
