create table password_reset_token (
  token_hash char(64) primary key,
  user_id uuid not null references app_user(id) on delete cascade,
  expires_at timestamptz not null
);
create table profile_photo (
  user_id uuid primary key references app_user(id) on delete cascade,
  content bytea not null,
  mime_type varchar(30) not null
);
