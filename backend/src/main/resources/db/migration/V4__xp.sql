create table xp_transaction (
  id uuid primary key,
  user_id uuid not null references app_user(id) on delete cascade,
  amount integer not null,
  kind varchar(10) not null check (kind in ('GRANT','REVERSAL')),
  category varchar(20) not null check (category in ('ACTIVITY','SELF_DECLARED','REST','CHALLENGE')),
  source_id uuid not null,
  reference_date date not null,
  reason varchar(200) not null,
  rule_version smallint not null,
  created_at timestamptz not null default now(),
  unique (user_id, category, source_id, kind),
  check ((kind = 'GRANT' and amount > 0) or (kind = 'REVERSAL' and amount < 0))
);
create index xp_user_date on xp_transaction (user_id, reference_date);
create function xp_immutable() returns trigger language plpgsql as
  $$ begin raise exception 'xp_transaction não pode ser alterada'; end $$;
create trigger xp_no_update before update on xp_transaction for each row execute function xp_immutable();
