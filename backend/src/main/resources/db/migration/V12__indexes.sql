create index exercise_set_session on exercise_set (session_id);
create index mission_history_mission on mission_history (mission_id);
create index password_reset_user on password_reset_token (user_id);
create index mission_user_status on mission (user_id, status, due_date);
