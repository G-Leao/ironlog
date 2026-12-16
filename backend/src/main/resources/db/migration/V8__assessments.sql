create table attribute_assessment (
  id uuid primary key,
  user_id uuid not null references app_user(id) on delete cascade,
  test_code varchar(20) not null,
  value numeric(8,2) not null,
  assessed_at date not null,
  created_at timestamptz not null default now()
);
create index assessment_user on attribute_assessment (user_id, test_code, assessed_at);
