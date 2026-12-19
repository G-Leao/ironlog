create table message_template (
  id integer generated always as identity primary key,
  context varchar(30) not null,
  text varchar(200) not null,
  unique (context, text)
);
create table message_delivery (
  id bigint generated always as identity primary key,
  user_id uuid not null references app_user(id) on delete cascade,
  template_id integer not null references message_template(id),
  shown_at timestamptz not null default now()
);
create index message_delivery_user on message_delivery (user_id, template_id, shown_at desc);
insert into message_template (context, text) values
 ('APP_OPEN', 'Seu progresso depende das decisões que você toma hoje.'),
 ('APP_OPEN', 'Consistência se constrói em dias comuns, não em dias perfeitos.'),
 ('APP_OPEN', 'O plano só vira resultado quando vira registro.'),
 ('MISSION_COMPLETED', 'Compromisso cumprido. Progresso registrado.'),
 ('MISSION_COMPLETED', 'Missão concluída. O registro agora faz parte do seu histórico.'),
 ('MISSION_COMPLETED', 'Feito. Um compromisso a menos pendente e um a mais na sua consistência.'),
 ('LEVEL_UP', 'Novo nível alcançado. Sua consistência está construindo resultados.'),
 ('LEVEL_UP', 'Nível acima. O próximo exige mais, e o método continua o mesmo.'),
 ('MISSION_MISSED', 'O compromisso não foi cumprido. Analise o que aconteceu e reorganize sua estratégia.'),
 ('MISSION_MISSED', 'Missão perdida. O XP conquistado continua seu. Ajuste o plano e siga.'),
 ('NEW_RECORD', 'Novo recorde registrado. Sua evolução agora tem uma referência mensurável.'),
 ('NEW_RECORD', 'Marca superada. A referência agora é essa.'),
 ('CHALLENGE_STARTED', 'Um novo objetivo foi estabelecido. O prazo começou.'),
 ('CHALLENGE_STARTED', 'Desafio aberto. Cada registro válido conta a partir de agora.');
