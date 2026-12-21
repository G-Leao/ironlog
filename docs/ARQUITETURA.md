# Arquitetura

## Visão geral

Monólito modular: um backend, um banco e um frontend de página única. Microsserviços trariam custo operacional e falhas distribuídas sem benefício neste estágio.

```text
Navegador (React + TypeScript)
        |  HTTPS, mesma origem (/api)
Spring Boot  ──  identity | player | planning | missions | challenges
                 training | progression | analytics | messages | assessment
        |
PostgreSQL 18  (migrations Flyway)
```

## Módulos e dependências

Um teste automatizado (`ModuleBoundariesTest`) falha se um módulo importar alguém fora desta lista.

| Módulo | Responsabilidade | Pode depender de |
|---|---|---|
| `shared` | Tratamento de erros e utilitários de log | n/a |
| `player` | Perfil do jogador | n/a |
| `identity` | Cadastro, login, perfil, foto, senha | `player`, `shared` |
| `progression` | XP, níveis, patentes, transações | `identity` |
| `planning` | Disponibilidade semanal | `identity` |
| `assessment` | Avaliações físicas | `identity`, `achievements` |
| `achievements` | Conquistas | `identity`, `progression` |
| `messages` | Mensagens do sistema | `identity` |
| `missions` | Missões, sugestões, consistência | `identity`, `progression`, `achievements` |
| `challenges` | Desafios e sugestões do sistema | `identity`, `progression`, `missions`, `achievements` |
| `training` | Treinos, recordes, alerta de recuperação | `identity`, `progression`, `missions`, `challenges` |
| `analytics` | Séries para o painel | `identity`, `missions` |

Quem altera dados de outro módulo usa a classe de entrada dele (`MissionLinks`, `ChallengeLinks`, `ProgressionService`, `AchievementService`). Leituras por SQL entre módulos existem (painel, mensagens, conquistas, desafios), mas são somente leitura: as escritas passam sempre pelo módulo dono do dado.

## Fluxo principal: registrar um treino

Tudo em uma única transação:

1. Valida o treino (plausibilidade) e grava a sessão e as séries.
2. Se há missão vinculada, conclui a missão (trava a linha da missão).
3. Concede o XP (trava o perfil, confere duplicidade e limite do dia, grava a transação e atualiza o saldo).
4. Reavalia os desafios (conclui os que atingiram a meta, reabre os que deixaram de atingir).
5. Detecta novos recordes e devolve o resultado.

Corrigir o treino percorre o caminho inverso, na mesma ordem de bloqueios.

## Decisões e desvios do planejamento

| Tema | Decisão |
|---|---|
| Acesso a dados | JPA para entidades simples (usuário, perfil). `JdbcClient` com SQL explícito onde há agregações, bloqueios e relatórios. |
| Recordes | Calculados dos treinos válidos, sem tabela própria. Corrigir um treino ajusta os recordes automaticamente. |
| Gráficos | SVG próprio, sem biblioteca. São só dois tipos de gráfico, e o visual segue a identidade do projeto. |
| Tipos da API | Não são gerados a partir de OpenAPI. O contrato é protegido pelos testes de integração. |
| Tarefas agendadas | Evitadas. Missões vencidas e desafios são reavaliados no acesso, de forma idempotente. |
| Autenticação | Sessão em cookie no PostgreSQL, em vez de JWT, para permitir encerrar sessões. |
| Armazenamento da foto | Coluna no PostgreSQL, sem serviço externo no MVP. Migrar para armazenamento de objetos exigiria isolar o acesso, hoje feito direto no controlador. |
| Tempo | Datas de negócio usam o fuso do usuário. Instantes são guardados em UTC. |
| Interface | Telas carregadas sob demanda. Navegação inferior no celular. |

## Estratégia de testes

- **Back-end:** testes de integração contra um PostgreSQL real (Testcontainers). Cobrem autenticação e isolamento, segurança (cabeçalhos, CSRF, endpoints protegidos), XP (inclusive requisições simultâneas), missões, treinos, desafios, consistência, análises e mensagens. Um teste confere as fronteiras entre módulos.
- **Frontend:** testes unitários (Vitest e Testing Library) de acesso à API, gráficos e formatação.
- **CI:** o GitHub Actions executa os dois conjuntos e a compilação do frontend a cada `push` e `pull_request`.

## Pendências conhecidas

- Testes de ponta a ponta no navegador.
- Medição de desempenho sob carga. As melhorias feitas até aqui são estruturais (índices, compressão, carregamento sob demanda).
- Auditoria de acessibilidade com leitor de tela.
