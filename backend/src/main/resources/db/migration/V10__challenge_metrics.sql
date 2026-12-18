alter table challenge drop constraint challenge_metric_check;
alter table challenge add constraint challenge_metric_check
  check (metric in ('RUN_DISTANCE','SESSIONS','EXERCISE_REPS','CONSISTENCY','PR_BEAT'));
create table challenge_suggestion_dismissal (
  user_id uuid not null references app_user(id) on delete cascade,
  kind varchar(20) not null,
  dismissed_at timestamptz not null default now(),
  primary key (user_id, kind)
);
