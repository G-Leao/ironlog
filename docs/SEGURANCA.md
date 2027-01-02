# Segurança

## Autenticação e sessão

- Senhas com **Argon2id** (parâmetros recomendados pelo Spring Security), entre 10 e 128 caracteres.
- Sessão em cookie **HttpOnly** e `SameSite=Lax`, guardada no PostgreSQL, com validade de 7 dias. O atributo `Secure` é controlado por `COOKIE_SECURE` (padrão ligado).
- Nenhum token fica acessível ao JavaScript.
- **Limite de tentativas:** 5 por 15 minutos para cada combinação de IP e e-mail no login e no pedido de redefinição; 60 por IP no cadastro, 10 por IP no uso do token de redefinição; 20 exportações e 300 escritas na API por conta (ou IP) na mesma janela.
- **Redefinição de senha:** token de 32 bytes aleatórios, guardado apenas como hash SHA-256, válido por 30 minutos e de uso único. Ao redefinir, todas as sessões abertas do usuário são encerradas. A resposta do pedido é sempre a mesma, exista ou não o e-mail.

## Autorização e isolamento

- A identidade vem sempre da sessão. Nenhuma rota aceita um identificador de usuário vindo do cliente.
- Toda consulta e alteração filtra por usuário. Recurso de outra conta responde 404.
- Testes automatizados conferem que cada endpoint de dados exige login e que contas diferentes não enxergam os dados uma da outra.

## Requisições

- **CSRF** com token em cookie e cabeçalho (modelo para aplicações de página única). Escrita sem token é recusada, inclusive o login.
- **Validação** de entrada na borda (Bean Validation) e de plausibilidade no domínio. O banco reforça com restrições de unicidade, checagens e chaves estrangeiras.
- **Cabeçalhos** de toda resposta da API: `Content-Security-Policy` restritiva com `frame-ancestors 'none'`, `X-Content-Type-Options: nosniff`, `Referrer-Policy: no-referrer`, `Permissions-Policy` sem câmera, microfone ou localização e `Cache-Control: no-store` nos dados da conta.
- **Foto de perfil:** só JPEG e PNG de até 2 MB e 25 milhões de pixels. A imagem é recortada, redimensionada e recodificada, o que descarta metadados (inclusive localização) e qualquer conteúdo que não seja imagem.

## Erros e registros

- Erro inesperado devolve só um código de referência. O detalhe fica no registro do servidor, e a mensagem e a pilha não vão para o cliente.
- Registros de segurança: login (sucesso, falha e bloqueio), cadastro, redefinição de senha, estorno de XP e correção de treino. E-mails aparecem mascarados, e senhas e tokens nunca são registrados.

## Integridade dos dados

- Transações de XP são imutáveis (gatilho no banco) e únicas por origem.
- Concessões e correções do mesmo usuário são serializadas com bloqueio de linha do perfil.
- Ordem de bloqueio, para evitar impasse: sessão de treino, missão, perfil, desafio.

## Privacidade e direitos

- Política de Privacidade e Termos de Uso públicos em `/privacidade` e `/termos`, ligados na página inicial, no cadastro e no perfil.
- Exportação dos próprios dados em JSON e exclusão da conta com confirmação de senha em `/api/account/export` e `DELETE /api/account`; a conta de demonstração não pode ser excluída por visitantes.
- Sem publicidade, análise de audiência, inteligência artificial ou pagamento no produto; só cookies essenciais de sessão e CSRF.

## Limitações conhecidas

- O cadastro revela se um e-mail já existe (resposta 409), agora com limite por IP.
- O limite de login fica em memória: vale para uma instância e zera ao reiniciar.
- Não há autenticação em dois fatores nem verificação do e-mail no cadastro.
- Falha no envio do e-mail de redefinição é registrada, mas o usuário não é avisado (por desenho, para não revelar se o e-mail existe).
- Os registros de treino são autodeclarados.

## Lista para publicar em produção

1. Servir tudo por **HTTPS** e manter `COOKIE_SECURE` ligado.
2. Trocar as credenciais do banco por segredos fortes, fora do repositório.
3. Definir `APP_URL`, `MAIL_FROM` e as variáveis `SMTP_*` de um servidor de e-mail real.
4. Atrás de proxy ou balanceador, definir `FORWARD_HEADERS_STRATEGY=framework`.
5. Configurar no servidor do frontend uma política de conteúdo, por exemplo:
   `default-src 'self'; script-src 'self'; style-src 'self' https://fonts.googleapis.com; style-src-attr 'unsafe-inline'; font-src https://fonts.gstatic.com; img-src 'self' data:; connect-src 'self'; frame-ancestors 'none'; base-uri 'self'; form-action 'self'`
6. Ativar backup automático do PostgreSQL e testar a restauração.
7. Servir o frontend e a API na mesma origem (ou com proxy de `/api`), como no ambiente local.
