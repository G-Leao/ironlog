
 <div align="center">

# IRON.LOG

### Disciplina não é intenção. É registro, consistência e evolução.

**Um sistema de evolução pessoal que transforma planejamento, treinamento e hábitos em progresso mensurável.**

![Java](https://img.shields.io/badge/Java-25-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-4.2-6DB33F?style=for-the-badge&logo=springboot&logoColor=white)
![React](https://img.shields.io/badge/React-19-149ECA?style=for-the-badge&logo=react&logoColor=white)
![TypeScript](https://img.shields.io/badge/TypeScript-7-3178C6?style=for-the-badge&logo=typescript&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-18-4169E1?style=for-the-badge&logo=postgresql&logoColor=white)

</div>

---

## Sobre o projeto

O **IRON.LOG** é uma aplicação web voltada à construção de consistência. A ideia é conectar o que precisa ser feito, o que foi planejado e o que realmente foi executado em um único fluxo.

Em vez de tratar cada treino ou tarefa como um evento isolado, o sistema organiza a rotina por disponibilidade, transforma o planejamento em missões e registra a evolução por meio de uma progressão baseada em XP, níveis e patentes.

O objetivo não é recompensar atividade a qualquer custo. O sistema possui regras para limitar ganhos, impedir duplicidades e permitir a correção de registros sem transformar a progressão em uma contagem arbitrária.

> **Planeje com intenção. Execute com consistência. Registre sua evolução.**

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
- Categorias para calistenia, musculação, corrida, judô, mobilidade, atividades personalizadas, tarefas pessoais e descanso.
- Definição de dificuldade, data planejada e prazo.
- Ciclo de status: pendente, em andamento, concluída, cancelada ou perdida.
- Histórico de alterações da missão.
- Sugestões automáticas com base na disponibilidade semanal.
- Aceitar ou dispensar sugestões sem gerar missões duplicadas.

### Registro de atividades
- **Calistenia e musculação:** exercícios, séries, repetições, carga e duração.
- **Corrida:** distância, duração e ritmo calculado.
- **Judô:** tipo de atividade, técnicas e rounds de randori.
- **Mobilidade e atividades personalizadas.**
- Associação entre uma sessão de treino e uma missão.
- Histórico das sessões registradas.
- Correção de sessões com reversão do XP e reabertura da missão vinculada, quando aplicável.

### Rotina e disponibilidade
- Configuração dos sete dias da semana.
- Diferenciação entre dias de treino, descanso e dias não planejados.
- Seleção das modalidades previstas em cada dia.
- Consideração do fuso horário do usuário no planejamento.

### Conta e segurança
- Cadastro e autenticação.
- Sessões persistidas no banco de dados.
- Senhas protegidas com Argon2.
- Limitação de tentativas de login.
- Fluxo de redefinição de senha por token com expiração.
- Isolamento dos dados por usuário.
- Validação de entradas na API.

---

## Sistema de progressão

A progressão é tratada como uma regra de domínio, não como um contador controlado diretamente pela interface.

Toda concessão de XP passa pelo `ProgressionService`, responsável por aplicar as regras antes de registrar a transação.

O fluxo considera:

1. **Validação temporal:** registros futuros não geram XP; atividades antigas fora da janela permitida também são recusadas.
2. **Serialização por usuário:** o perfil é bloqueado com `SELECT ... FOR UPDATE` antes da verificação de duplicidade.
3. **Idempotência:** a mesma origem não pode conceder XP repetidamente.
4. **Limites diários:** cada categoria possui seu próprio limite de concessões.
5. **Registro transacional:** a transação de XP e o saldo acumulado são atualizados na mesma operação.
6. **Correção:** quando um registro válido é desfeito, uma transação de reversão preserva o histórico em vez de apagar o evento original.

Esse desenho reduz condições de corrida, evita recompensas duplicadas em requisições concorrentes e mantém rastreabilidade das alterações.

### Patentes

| Nível | Patente |
|:---:|---|
| 1–4 | Base |
| 5–9 | Ferro |
| 10–19 | Aço |
| 20–34 | Titânio |
| 35+ | Tungstênio |

A experiência necessária para cada nível é calculada por uma regra progressiva implementada no backend.

---

## Arquitetura

O projeto utiliza uma arquitetura separada entre frontend e backend, com o PostgreSQL como persistência principal.

```mermaid
flowchart TD
    U[Usuário] --> FE[React + TypeScript]
    FE -->|HTTP /api| API[Spring Boot REST API]
    API --> AUTH[Autenticação e autorização]
    API --> DOMAIN[Serviços de domínio]
    DOMAIN --> PROG[ProgressionService]
    DOMAIN --> MISS[Missões e planejamento]
    DOMAIN --> TRAIN[Registro de atividades]
    AUTH --> DB[(PostgreSQL)]
    PROG --> DB
    MISS --> DB
    TRAIN --> DB
```

### Backend

Organizado por domínio:

```text
backend/src/main/java/dev/ironlog/
├── identity/       # Cadastro, autenticação, perfil e segurança
├── missions/       # Ciclo de vida das missões e sugestões
├── planning/       # Disponibilidade semanal
├── player/         # Perfil do jogador
├── progression/    # XP, níveis, patentes e regras
├── training/       # Registro e histórico de atividades
└── shared/         # Tratamento compartilhado de erros
```

### Frontend

```text
frontend/src/
├── Auth.tsx
├── Home.tsx
├── Missions.tsx
├── Profile.tsx
├── Shell.tsx
├── Suggestions.tsx
├── Training.tsx
├── Week.tsx
├── api.ts
└── app.module.css
```

A interface é construída em React e TypeScript, com navegação por rotas e gerenciamento de dados assíncronos.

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
└── V7__training.sql
```

---

## Stack tecnológica

| Camada | Tecnologias |
|---|---|
| Frontend | React 19, TypeScript 7, Vite 8 |
| Interface e formulários | CSS Modules, React Hook Form, Zod |
| Dados no frontend | TanStack Query |
| Backend | Java 25, Spring Boot 4.2 |
| API | Spring MVC, Bean Validation |
| Segurança | Spring Security, Argon2, sessões JDBC |
| Persistência | Spring Data JPA, JdbcClient |
| Banco de dados | PostgreSQL 18 |
| Versionamento do banco | Flyway |
| Ambiente local | Docker Compose |
| Testes | JUnit, Spring Boot Test, Testcontainers |
| CI | GitHub Actions |

---

## Executando localmente

### Pré-requisitos

- Java 25
- Maven
- Node.js 24 ou superior
- npm
- Docker e Docker Compose

### 1. Clone o repositório

```bash
git clone URL_DO_REPOSITORIO
cd ironlog
```

### 2. Inicie o PostgreSQL

Na raiz do projeto:

```bash
docker compose up -d db
```

O banco ficará disponível localmente em `localhost:5440`.

Configuração padrão do ambiente de desenvolvimento:

| Variável | Valor |
|---|---|
| Database | `ironlog` |
| User | `ironlog` |
| Password | `ironlog-local` |
| Port | `5440` |

### 3. Inicie o backend

Em um terminal:

```bash
cd backend
mvn spring-boot:run
```

A API ficará disponível em:

```text
http://localhost:8080
```

As migrations do Flyway são aplicadas na inicialização.

### 4. Inicie o frontend

Em outro terminal:

```bash
cd frontend
npm ci
npm run dev
```

A aplicação ficará disponível em:

```text
http://localhost:5173
```

O Vite encaminha as requisições `/api` para o backend em `localhost:8080`.

### 5. Build do frontend

```bash
npm run build
```

### 6. Verificação do backend

Na raiz do projeto:

```bash
mvn -f backend/pom.xml verify
```

---

## Configuração de ambiente

O backend aceita configuração por variáveis de ambiente. Os valores abaixo são defaults de desenvolvimento definidos pela aplicação:

| Variável | Finalidade |
|---|---|
| `DB_URL` | URL JDBC do PostgreSQL |
| `DB_USER` | Usuário do banco |
| `DB_PASSWORD` | Senha do banco |
| `COOKIE_SECURE` | Define o atributo Secure do cookie de sessão |
| `APP_URL` | URL pública usada nos links de redefinição de senha |
| `MAIL_FROM` | Remetente dos e-mails de redefinição |

Para redefinição de senha por e-mail, configure também as propriedades SMTP reconhecidas pelo Spring Boot, como `spring.mail.host`, `spring.mail.port`, `spring.mail.username` e `spring.mail.password`.

**Importante:** as credenciais presentes no Docker Compose são exclusivamente para desenvolvimento local. Em produção, utilize credenciais fortes, segredos externos e HTTPS. Configure `COOKIE_SECURE` de acordo com o ambiente publicado.

---

## Testes e integração contínua

O projeto possui testes de backend cobrindo áreas importantes do domínio, incluindo:

- Isolamento de autenticação e dados entre usuários.
- Regras e transições de missões.
- Planejamento e perfil.
- Progressão e concessão de XP.
- Redefinição de senha e foto.
- Sugestões automáticas.
- Registro e correção de atividades.

O GitHub Actions executa verificações independentes para backend e frontend a cada `push` e `pull_request`:

- Backend: `mvn verify`, utilizando Java 25.
- Frontend: instalação limpa com `npm ci` e compilação com `npm run build`.

---

## Princípios de engenharia

Algumas decisões importantes orientam o desenvolvimento do IRON.LOG:

- **Regras críticas no backend:** a interface não é responsável por decidir quanto XP um usuário recebe.
- **Consistência transacional:** alterações relacionadas a missões, atividades e progressão devem preservar a integridade dos dados.
- **Concorrência considerada:** operações sensíveis utilizam bloqueios no banco para evitar que requisições simultâneas violem as regras.
- **Histórico rastreável:** correções são registradas por transações de reversão e histórico de alterações.
- **Validação em múltiplas camadas:** dados são validados na entrada da API e protegidos pelas regras de domínio.
- **Evolução controlada:** migrations versionadas mantêm o schema explícito.
- **Isolamento por usuário:** operações consultam e alteram dados dentro do contexto autenticado.

---

## Roadmap

Espaço reservado para evoluções futuras do produto. As próximas entregas devem ser documentadas conforme forem implementadas, sem confundir planejamento com funcionalidades já disponíveis.

---

## Autor

**Gustavo Leão**

Estudante de Engenharia de Software e desenvolvedor com foco em construir aplicações completas, explorando arquitetura backend, desenvolvimento frontend, modelagem de dados e engenharia de software.

- GitHub: [@G-Leao](https://github.com/G-Leao)
- LinkedIn: [Gustavo Leão](https://linkedin.com/in/Gustavo-leaodev)

---

<div align="center">

**IRON.LOG — Earn your progress.**

*Consistency is built, not claimed.*

</div>
