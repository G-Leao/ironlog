# Implantação

O IRON.LOG é publicado como **um único contêiner**: a API em Spring Boot serve também o frontend compilado. Assim, páginas e API ficam na mesma origem, e os cookies de sessão e o token CSRF funcionam sem configuração extra de CORS.

```text
Navegador ──HTTPS──> Cloud Run (contêiner: API + frontend) ──SSL──> Neon (PostgreSQL)
```

## Caminho recomendado: Cloud Run + Neon

Custo esperado: **US$ 0** para uso de portfólio, dentro das faixas gratuitas. Confira os limites atuais nas páginas de preços antes de começar, porque eles mudam.

### 1. Banco de dados no Neon

1. Crie uma conta em neon.com (o plano gratuito não pede cartão).
2. Crie um projeto chamado `ironlog`, na região **AWS US East (N. Virginia)**. A região fica perto do Cloud Run da etapa 2, o que evita lentidão nas consultas.
3. Na tela de conexão, copie o **host direto** (sem `-pooler` no nome), o nome do banco, o usuário e a senha.
4. Monte a URL do Java:

```text
DB_URL=jdbc:postgresql://HOST_DIRETO/NOME_DO_BANCO?sslmode=require
DB_USER=usuario
DB_PASSWORD=senha
```

Use o host direto porque o Flyway usa bloqueios de sessão, que não combinam com o modo de pool do Neon.

### 2. Aplicação no Cloud Run

1. No console do Google Cloud, crie um projeto e ative o faturamento. Cadastre um **alerta de orçamento** de US$ 1.
2. Abra o Cloud Run e escolha **Criar serviço**, depois **Implantar continuamente a partir de um repositório**.
3. Conecte o GitHub, escolha `G-Leao/ironlog`, a branch `main` e o tipo de build **Dockerfile** (caminho `/Dockerfile`).
4. Configurações do serviço:

| Item | Valor |
|---|---|
| Região | `us-east1` |
| Autenticação | Permitir invocações não autenticadas |
| Faturamento | Baseado em requisições |
| Instâncias mínimas | 0 |
| Instâncias máximas | 1 |
| CPU e memória | 1 vCPU e 1 GiB |
| Startup CPU boost | Ligado |

Limitar a uma instância mantém o custo sob controle e garante que o limite de tentativas de login (que fica em memória) valha para todos.

5. Variáveis de ambiente:

| Variável | Valor |
|---|---|
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | Os valores do Neon |
| `COOKIE_SECURE` | `true` |
| `FORWARD_HEADERS_STRATEGY` | `framework` |
| `APP_URL` | A URL do serviço (depois da primeira publicação, edite e publique de novo) |

6. Crie o serviço. O primeiro build leva alguns minutos.

### 3. Conferir

1. Abra `https://SEU-SERVICO.../api/health`. Deve responder `{"status":"UP"}`.
2. Abra a raiz, crie uma conta e registre um treino.
3. Nos registros do Cloud Run, procure as linhas do Flyway aplicando as migrations V1 a V13.
4. No console do Neon, confira se as tabelas existem.

O primeiro acesso depois de um período parado é mais lento, porque o contêiner e o banco acordam. Os acessos seguintes são rápidos.

### 4. Atualizações

Cada `git push` na `main` dispara um novo build e publica sozinho. Se uma versão quebrar, o Cloud Run permite voltar para a revisão anterior em um clique.

## E-mail de redefinição de senha (opcional)

Sem servidor de e-mail configurado, o pedido de redefinição não envia nada (o erro fica nos registros). Para ativar, use um provedor de e-mail transacional com plano gratuito (por exemplo Brevo ou Resend; confira o plano atual) e defina:

| Variável | Valor |
|---|---|
| `SMTP_HOST`, `SMTP_PORT` | Dados do provedor (normalmente porta 587) |
| `SMTP_USER`, `SMTP_PASSWORD` | Credenciais do provedor |
| `SMTP_AUTH`, `SMTP_TLS` | `true` e `true` |
| `MAIL_FROM` | Remetente verificado no provedor |

## Plano B: Render + Neon

Serve se você não quiser cadastrar cartão. O banco continua no Neon (o banco gratuito do Render expira em 30 dias).

1. No Render, crie um **Web Service** a partir do repositório, com ambiente **Docker** e plano **Free**.
2. Use as mesmas variáveis da tabela acima.
3. Defina o caminho de verificação de saúde como `/api/health`.

Limitação: o plano gratuito tem 0,1 de CPU e dorme depois de 15 minutos sem acesso, então o primeiro acesso pode levar mais de um minuto.

## Problemas comuns

| Sintoma | Causa provável |
|---|---|
| Contêiner não inicia | Variáveis `DB_*` erradas. Veja os registros: o erro de conexão aparece no começo. |
| Login funciona mas a sessão some | `FORWARD_HEADERS_STRATEGY` ausente ou `COOKIE_SECURE` incorreto. |
| Primeira requisição demora | Contêiner e banco acordando. É esperado no plano gratuito. |
| Erro 403 ao entrar | Abra a página de novo para renovar o token CSRF. |
| Página em branco | Veja o console do navegador: pode ser uma política de conteúdo bloqueando um recurso externo. |
