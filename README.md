<div align="center">

<img src="docs/banner.svg" alt="IRON.LOG: planeje com intenção, execute com consistência, registre sua evolução" width="100%">

### Disciplina não é intenção. É registro, consistência e evolução.

**[▶ Abrir a demonstração](https://ironlog-pivm.onrender.com)**

**Um sistema de evolução pessoal que transforma planejamento, treinamento e hábitos em progresso mensurável.**

![Java](https://img.shields.io/badge/Java-25-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-4.2-6DB33F?style=for-the-badge&logo=springboot&logoColor=white)
![React](https://img.shields.io/badge/React-19-149ECA?style=for-the-badge&logo=react&logoColor=white)
![TypeScript](https://img.shields.io/badge/TypeScript-7-3178C6?style=for-the-badge&logo=typescript&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-18-4169E1?style=for-the-badge&logo=postgresql&logoColor=white)

</div>

<img src="docs/divider.svg" alt="" width="100%">

## Sobre o projeto

O **IRON.LOG** é uma aplicação web voltada à construção de consistência. A ideia é conectar o que precisa ser feito, o que foi planejado e o que realmente foi executado em um único fluxo.

Em vez de tratar cada treino ou tarefa como um evento isolado, o sistema organiza a rotina por disponibilidade, transforma o planejamento em missões e registra a evolução por meio de uma progressão baseada em XP, níveis e patentes.

O objetivo não é recompensar atividade a qualquer custo. O sistema possui regras para limitar ganhos, impedir duplicidades e permitir a correção de registros sem transformar a progressão em uma contagem arbitrária.

> **Planeje com intenção. Execute com consistência. Registre sua evolução.**

## Status do projeto

O desenvolvimento acontece em etapas, e cada uma só é considerada pronta depois de validada com testes.

| Etapa | Entrega | Situação |
|---|---|---|
| 1 | Planejamento e arquitetura | Concluída |
| 2 | Fundação: conta, login, perfil, disponibilidade, interface responsiva | Concluída |
| 3 | Motor de XP e níveis | Concluída |
| 4 | Missões e sugestões do sistema | Concluída |
| 5 | Treinos, recordes e avaliações físicas | Concluída |
| 6 | Desafios com progresso automático | Concluída |
| 7 | Dashboard, gráficos de evolução e mensagens do sistema | Concluída |
| 8 | Segurança, testes, desempenho e documentação final | Em finalização |

A preparação para publicação já está no repositório: `Dockerfile` único (a API serve também o frontend compilado), endpoint de saúde em `/api/health`, fallback de SPA, política de segurança de conteúdo (CSP) e guia de implantação em [`docs/IMPLANTACAO.md`](docs/IMPLANTACAO.md). A demonstração pública está em [ironlog-pivm.onrender.com](https://ironlog-pivm.onrender.com) e a conta demo está descrita no fim deste README. No plano gratuito o serviço dorme sem uso, então o primeiro acesso pode demorar.

<img src="docs/divider.svg" alt="" width="100%">

## Funcionalidades

### Progressão e níveis
- Sistema centralizado de experiência (XP).
- Níveis calculados a partir da experiência acumulada.
- Patentes: Base, Ferro, Aço, Titânio e Tungstênio.
- Histórico de transações de XP.
- Limites por categoria e regras de concessão.
- Estorno de experiência quando um registro é corrigido.

### Missões e planejamento
- Criação e edição de missões pessoais.
- Categorias para calistenia, musculação, corrida, judô, mobilidade, atividades personalizadas, objetivos pessoais e descanso.
- Definição de dificuldade, data planejada e prazo.
- Ciclo de status: pendente, em andamento, concluída, cancelada ou perdida.
- Histórico de alterações da missão.
- Sugestões automáticas com base na disponibilidade semanal, com o motivo de cada sugestão.
- Aceitar ou dispensar sugestões sem gerar missões duplicadas.
- Teto de dificuldade calculado a partir do histórico recente.

### Registro de atividades
- **Calistenia e musculação:** exercícios, séries, repetições, carga e duração.
- **Corrida:** distância, duração e ritmo calculado.
- **Judô:** tipo de atividade, técnicas e rodadas de randori.
- **Mobilidade e atividades personalizadas.**
- Validação de plausibilidade, como ritmo impossível ou treino no futuro.
- Associação entre uma sessão de treino e uma missão.
- Histórico das sessões, com comparação em relação ao treino anterior da mesma modalidade.
- Correção de sessões com reversão do XP e reabertura da missão vinculada, quando aplicável.

### Desafios
- Desafios pessoais com meta mensurável e prazo de até 90 dias: distância de corrida, quantidade de treinos ou repetições de um exercício.
- Progresso calculado automaticamente a partir dos treinos válidos, sem campo editável.
- Recompensa única, limitada pelo tamanho da meta e pelo histórico do usuário.
- Se um treino que cumpria a meta é corrigido, o desafio é reavaliado e o XP, estornado.

### Recordes e indicadores físicos
- Recordes pessoais calculados a partir dos treinos válidos: corrida mais longa, melhor ritmo, carga máxima e repetições máximas por exercício.
- Avaliações físicas registradas pelo próprio usuário: barras fixas, 5 km, 400 m e sentar e alcançar.
- Evolução de cada indicador em relação à primeira avaliação.
- Os indicadores vêm apenas de avaliações. O XP não altera nenhum deles.

### Perfil e conquistas
- Perfil com nome, foto, data de entrada, nível, patente, indicadores físicos e histórico de XP.
- Onze conquistas ligadas a fatos registrados (primeiros passos, acúmulo de treinos e quilômetros, consistência e patentes). Nenhuma depende de dias seguidos de treino, para não incentivar sobrecarga.

### Painel e progresso
- Tela inicial com nível e barra de XP, plano e missões de hoje, desafios ativos, consistência, resumo dos últimos 7 dias, atividades recentes e recordes atuais.
- Consistência semanal e mensal, calculada pelas missões cumpridas e perdidas, com critérios documentados. Descanso planejado, cancelamentos e dias sem planejamento ficam fora do cálculo.
- Aviso informativo de recuperação quando há muitos dias seguidos de treino.
- Tela de progresso com XP por dia, treinos por semana, consistência semanal, percentual de missões, distância e ritmo das corridas, evolução da carga por exercício e desafios concluídos.
- Os gráficos usam só dados registrados. Sem dados, o gráfico fica vazio.

### Mensagens do sistema
- Biblioteca de mensagens por contexto: abertura, missão concluída, nível, missão perdida, recorde e desafio iniciado.
- A mensagem menos vista recentemente é a escolhida, então o mesmo texto não se repete em sequência. A mensagem de abertura tem intervalo mínimo de 12 horas.

### Rotina e disponibilidade
- Configuração dos sete dias da semana.
- Diferenciação entre dias de treino, descanso e dias não planejados.
- Seleção das modalidades previstas em cada dia.
- Consideração do fuso horário do usuário no planejamento.

### Conta e segurança
- Cadastro e autenticação.
- Sessões persistidas no banco de dados (Spring Session JDBC), com expiração configurada.
- Senhas protegidas com Argon2.
- Limitação de tentativas de login.
- Redefinição de senha por link de uso único, com expiração de 30 minutos. Ao redefinir, as sessões abertas são encerradas.
- Foto de perfil recortada e recodificada, sem metadados da imagem original.
- Isolamento dos dados por usuário.
- Validação de entradas na API.
- Cabeçalhos de segurança e CSP; erros da API sem vazamento de detalhes internos.

### Interface
- Layout responsivo, com navegação inferior no celular.
- Rotas em português: `/` (início), `/missoes`, `/treinos`, `/desafios`, `/progresso`, `/semana`, `/perfil`, além de `/entrar`, `/cadastro`, `/esqueci` e `/redefinir-senha`.
- Manifest e ícones (`frontend/public/manifest.webmanifest`) para instalação como aplicativo. Não há modo offline.

<img src="docs/divider.svg" alt="" width="100%">

## Sistema de progressão

A progressão é tratada como uma regra de domínio, não como um contador controlado diretamente pela interface.

Toda concessão de XP passa pelo `ProgressionService`, responsável por aplicar as regras antes de registrar a transação.

O fluxo considera:

1. **Validação temporal:** registros futuros não geram XP. Atividades fora da janela de 72 horas continuam registradas, mas não geram XP.
2. **Serialização por usuário:** o perfil é bloqueado com `SELECT ... FOR UPDATE` antes da verificação de duplicidade.
3. **Idempotência:** a mesma origem não pode conceder XP repetidamente.
4. **Limites diários:** cada categoria possui seu próprio limite de concessões.
5. **Registro transacional:** a transação de XP e o saldo acumulado são atualizados na mesma operação.
6. **Correção:** quando um registro válido é desfeito, uma transação de reversão preserva o histórico em vez de apagar o evento original.

Esse desenho reduz condições de corrida, evita recompensas duplicadas em requisições concorrentes e mantém rastreabilidade das alterações.

### Patentes

<img src="docs/ranks.svg" alt="Patentes: Base (nível 1, 0 XP), Ferro (nível 5, 700 XP), Aço (nível 10, 2.700 XP), Titânio (nível 20, 10.450 XP) e Tungstênio (nível 35, 31.450 XP)" width="100%">

| Nível | Patente | XP total para entrar |
|:---:|---|---:|
| 1 a 4 | Base | 0 |
| 5 a 9 | Ferro | 700 |
| 10 a 19 | Aço | 2.700 |
| 20 a 34 | Titânio | 10.450 |
| 35+ | Tungstênio | 31.450 |

A experiência total para chegar ao nível *n* é `25 × (n − 1) × (n + 2)`, calculada no backend.

<img src="docs/divider.svg" alt="" width="100%">

## Arquitetura

O projeto utiliza uma arquitetura separada entre frontend e backend, com o PostgreSQL como persistência principal. Em produção, os dois são publicados como **um único contêiner**: o build do frontend é copiado para os recursos estáticos da API, então páginas e API ficam na mesma origem (ver `Dockerfile` e [`docs/IMPLANTACAO.md`](docs/IMPLANTACAO.md)).

```mermaid
flowchart TD
    U[Usuário] --> FE[React + TypeScript]
    FE -->|HTTP /api| API[Spring Boot REST API]
    API --> AUTH[Autenticação e autorização]
    API --> DOMAIN[Serviços de domínio]
    DOMAIN --> PROG[ProgressionService]
    DOMAIN --> MISS[Missões e planejamento]
    DOMAIN --> TRAIN[Registro de atividades]
    DOMAIN --> ASSESS[Avaliações físicas]
    DOMAIN --> CHAL[Desafios]
    DOMAIN --> STATS[Análises e mensagens]
    AUTH --> DB[(PostgreSQL)]
    PROG --> DB
    MISS --> DB
    TRAIN --> DB
    ASSESS --> DB
    CHAL --> DB
    STATS --> DB
```

### Backend

Organizado por domínio:

```text
backend/src/main/java/dev/ironlog/
├── IronLogApplication.java  # Ponto de entrada
├── identity/       # Cadastro, autenticação, perfil, foto, redefinição de senha e segurança (incl. CSP e limite de login)
├── missions/       # Ciclo de vida das missões e sugestões
├── planning/       # Disponibilidade semanal
├── player/         # Perfil do jogador
├── progression/    # XP, níveis, patentes e regras
├── training/       # Registro, histórico e recordes
├── assessment/     # Avaliações físicas
├── analytics/      # Séries para o painel de progresso
├── achievements/   # Conquistas
├── messages/       # Mensagens do sistema
├── challenges/     # Desafios com progresso automático
└── shared/         # Erros da API, health check, logs e fallback de SPA
```

### Frontend

```text
frontend/src/
├── main.tsx          # Entrada, rotas e React Query
├── Auth.tsx
├── Home.tsx
├── Missions.tsx
├── Suggestions.tsx
├── Training.tsx
├── Challenges.tsx
├── Progress.tsx
├── Charts.tsx
├── Week.tsx
├── Profile.tsx
├── Indicators.tsx
├── ProfileExtras.tsx
├── Shell.tsx
├── api.ts
├── format.ts
├── messages.ts
├── app.module.css
└── *.test.ts(x)      # Testes de API, gráficos e formatação
```

A interface é construída em React e TypeScript, com navegação por rotas (React Router) e gerenciamento de dados assíncronos (TanStack Query). As telas principais são carregadas sob demanda (`lazy`).

### Banco de dados

As alterações estruturais são versionadas com **Flyway**. O Hibernate utiliza `ddl-auto: validate`, deixando a evolução do schema sob controle das migrations.

```text
backend/src/main/resources/db/migration/
├── V1__foundation.sql
├── V2__availability.sql
├── V3__reset_and_photo.sql
├── V4__xp.sql
├── V5__missions.sql
├── V6__suggestions.sql
├── V7__training.sql
├── V8__assessments.sql
├── V9__challenges.sql
├── V10__challenge_metrics.sql
├── V11__messages.sql
├── V12__indexes.sql
└── V13__achievements.sql
```

<img src="docs/divider.svg" alt="" width="100%">

## Stack tecnológica

| Camada | Tecnologias |
|---|---|
| Frontend | React 19, TypeScript 7, Vite 8 |
| Interface e formulários | CSS Modules, React Hook Form, Zod |
| Dados e rotas no frontend | TanStack Query, React Router |
| Backend | Java 25, Spring Boot 4.2 |
| API | Spring MVC, Bean Validation |
| Segurança | Spring Security, Argon2, sessões JDBC, CSP |
| Persistência | Spring Data JPA, JdbcClient |
| Banco de dados | PostgreSQL 18 |
| Versionamento do banco | Flyway |
| Ambiente local | Docker Compose (banco) |
| Publicação | Docker (imagem única com API + frontend) |
| Testes | JUnit, Spring Boot Test, Testcontainers, Vitest, Testing Library |
| CI | GitHub Actions (backend, frontend e build da imagem Docker) |

<img src="docs/divider.svg" alt="" width="100%">

## Executando localmente

### Pré-requisitos

- Java 25
- Maven (o repositório não traz Maven Wrapper)
- Node.js 24 e npm
- Docker e Docker Compose

### 1. Clone o repositório

```bash
git clone https://github.com/G-Leao/ironlog.git
cd ironlog
```

### 2. Inicie o PostgreSQL

Na raiz do projeto:

```bash
docker compose up -d db
```

O banco ficará disponível localmente em `localhost:5440`. As credenciais de desenvolvimento estão definidas no `docker-compose.yml` e são os padrões aceitos pelo backend, servem apenas para uso local.

### 3. (Opcional) Inicie um servidor de e-mail de teste

Para testar a redefinição de senha, o [Mailpit](https://github.com/axllent/mailpit) recebe os e-mails localmente. A interface fica em `http://localhost:8025`.

```bash
docker run -d --name ironlog-mail -p 127.0.0.1:1025:1025 -p 127.0.0.1:8025:8025 axllent/mailpit
```

### 4. Inicie o backend

O cookie de sessão é `Secure` por padrão. Para rodar em HTTP local, desative isso apenas em desenvolvimento.

```bash
cd backend

# Linux e macOS
COOKIE_SECURE=false mvn spring-boot:run

# Windows (PowerShell)
$env:COOKIE_SECURE="false"; mvn spring-boot:run
```

A API ficará disponível em `http://localhost:8080` (verificação de saúde em `http://localhost:8080/api/health`). As migrations do Flyway são aplicadas na inicialização.

### 5. Inicie o frontend

Em outro terminal:

```bash
cd frontend
npm ci
npm run dev
```

A aplicação ficará disponível em `http://localhost:5173`. O Vite encaminha as requisições `/api` para o backend em `localhost:8080`.

### 6. Verificações

```bash
# Backend (precisa do Docker aberto, os testes sobem um PostgreSQL próprio)
mvn -f backend/pom.xml verify

# Frontend
cd frontend && npm test && npm run build
```

### Publicação com Docker

A imagem da raiz compila o frontend, empacota a API com os arquivos estáticos e roda como usuário sem privilégios, expondo a porta 8080:

```bash
docker build -t ironlog .
```

O passo a passo de publicação (Cloud Run + Neon, com alternativa no Render) está em [`docs/IMPLANTACAO.md`](docs/IMPLANTACAO.md).

## Configuração de ambiente

O backend aceita configuração por variáveis de ambiente. Os valores padrão são de desenvolvimento:

| Variável | Finalidade |
|---|---|
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | Conexão com o PostgreSQL |
| `DB_POOL` | Tamanho máximo do pool de conexões (Hikari) |
| `PORT` | Porta HTTP da aplicação (definida pela plataforma em produção) |
| `COOKIE_SECURE` | Atributo `Secure` do cookie de sessão (padrão: `true`) |
| `FORWARD_HEADERS_STRATEGY` | Estratégia para o IP real do cliente atrás de proxy/balanceador |
| `APP_URL` | URL pública usada nos links de redefinição de senha |
| `MAIL_FROM` | Remetente dos e-mails de redefinição |
| `SMTP_HOST`, `SMTP_PORT` | Servidor de e-mail |
| `SMTP_USER`, `SMTP_PASSWORD` | Credenciais do servidor de e-mail |
| `SMTP_AUTH`, `SMTP_TLS` | Autenticação e STARTTLS do servidor de e-mail |

**Importante:** as credenciais do Docker Compose são exclusivamente para desenvolvimento local. Em produção, use credenciais fortes, segredos externos e HTTPS, com `COOKIE_SECURE` ativo.

<img src="docs/divider.svg" alt="" width="100%">

## Testes e integração contínua

Os testes de backend rodam contra um PostgreSQL real, iniciado por Testcontainers, e cobrem áreas importantes do domínio:

- Isolamento de autenticação e dados entre usuários.
- Regras e transições de missões.
- Planejamento e perfil.
- Progressão e concessão de XP, inclusive requisições simultâneas.
- Redefinição de senha e foto.
- Sugestões automáticas e teto de dificuldade.
- Registro e correção de atividades.
- Recordes e avaliações físicas.
- Desafios, consistência, painel de progresso, mensagens e conquistas.
- Segurança: endpoints protegidos, cabeçalhos, proteção CSRF e erros sem vazamento de detalhes.
- Fronteiras entre módulos, para que as dependências não degradem com o tempo.
- Publicação: health check e comportamento da SPA servida pela API.

O GitHub Actions executa três verificações independentes a cada `push` e `pull_request`:

- Backend: `mvn verify`, com Java 25.
- Frontend: instalação limpa com `npm ci`, testes com `npm test` e compilação com `npm run build`, com Node 24.
- Docker: `docker build` da imagem de publicação.

## Princípios de engenharia

- **Regras críticas no backend:** a interface não decide quanto XP um usuário recebe.
- **Consistência transacional:** alterações relacionadas a missões, atividades e progressão preservam a integridade dos dados.
- **Concorrência considerada:** operações sensíveis usam bloqueios no banco para impedir que requisições simultâneas violem as regras.
- **Histórico rastreável:** correções são registradas por transações de reversão e histórico de alterações.
- **Validação em múltiplas camadas:** dados são validados na entrada da API e protegidos pelas regras de domínio.
- **Evolução controlada:** migrations versionadas mantêm o schema explícito.
- **Isolamento por usuário:** toda consulta e alteração acontece dentro do contexto autenticado.

## Limitações conhecidas

- Os registros de treino são autodeclarados. O sistema barra valores impossíveis e limita ganhos, mas não prova que o treino aconteceu.
- A limitação de tentativas de login fica em memória: vale para uma única instância do servidor e zera ao reiniciar.
- A foto de perfil não preserva a orientação gravada pela câmera, então fotos de celular podem ficar giradas.
- O cadastro revela se um e-mail já existe e não tem limite por IP.
- Os testes do frontend cobrem acesso à API, gráficos e formatação. Ainda não há testes de ponta a ponta no navegador.
- Não há modo offline.

## Documentação

- [Regras de negócio](docs/REGRAS_DE_NEGOCIO.md): XP, limites, missões, desafios, consistência e demais critérios.
- [Arquitetura](docs/ARQUITETURA.md): módulos, fluxos, decisões e estratégia de testes.
- [Segurança](docs/SEGURANCA.md): proteções, limitações e lista para publicar em produção.
- [Implantação](docs/IMPLANTACAO.md): publicação como contêiner único (Cloud Run + Neon, com alternativa no Render), variáveis de produção e problemas comuns.

## Ideias para o futuro

Fora do escopo atual, e só serão documentadas como funcionalidades quando existirem:

- Integração com relógios inteligentes.
- Assistente conversacional.
- Aplicativos nativos.
- Rankings entre usuários.

## Autor

**Gustavo Leão**

Estudante de Engenharia de Software e desenvolvedor com foco em construir aplicações completas, explorando arquitetura backend, desenvolvimento frontend, modelagem de dados e engenharia de software.

- GitHub: [@G-Leao](https://github.com/G-Leao)
- LinkedIn: [Gustavo Leão](https://linkedin.com/in/Gustavo-leaodev)

<div align="center">

**IRON.LOG: Earn your progress.**

*Consistency is built, not claimed.*

</div>

## Página inicial

Sem login, https://ironlog-pivm.onrender.com mostra uma página pública que apresenta o sistema, com atalhos para criar conta e entrar. Com login, a mesma rota abre o painel.

## Conta de demonstração

Demo: https://ironlog-pivm.onrender.com (botão **Ver demonstração**)

- E-mail: `demo@ironlog.dev`
- Senha: `Demo@2026`

É uma conta **pública**, com dados fictícios. Não registre informações pessoais nela: os dados são apagados e recriados sempre que o servidor reinicia. Nome, fuso e foto não podem ser alterados.

A conta só existe com a variável `DEMO_ENABLED=true` (padrão: `false`).
