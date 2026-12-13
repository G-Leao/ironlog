create table app_user (
  id uuid primary key,
  email varchar(254) not null unique check (email = lower(email)),
  password_hash varchar(255) not null,
  timezone varchar(64) not null
);
create table player_profile (
  user_id uuid primary key references app_user(id) on delete cascade,
  name varchar(80) not null,
  total_xp bigint not null default 0 check (total_xp >= 0),
  joined_at timestamptz not null default now()
);
create table spring_session (
  primary_id char(36) primary key,
  session_id char(36) not null unique,
  creation_time bigint not null,
  last_access_time bigint not null,
  max_inactive_interval int not null,
  expiry_time bigint not null,
  principal_name varchar(254)
);
create index spring_session_expiry on spring_session (expiry_time);
create index spring_session_principal on spring_session (principal_name);
create table spring_session_attributes (
  session_primary_id char(36) not null references spring_session(primary_id) on delete cascade,
  attribute_name varchar(200) not null,
  attribute_bytes bytea not null,
  primary key (session_primary_id, attribute_name)
);
