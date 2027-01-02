# Segurança

O IRON.LOG é um projeto pessoal, gratuito e em estudo de Java e Spring Boot. Não há programa de recompensa nem auditoria externa contratada.

## Como reportar

Encontrou uma vulnerabilidade? Reporte pelo perfil do responsável no GitHub (github.com/G-Leao), sem publicar detalhes exploráveis em issue pública e sem acessar dados de outra conta para provar o problema. Descreva o caminho afetado, o impacto e, se possível, os passos com uma conta sua de teste.

## Práticas adotadas

- Senhas com Argon2id; sessão em cookie HttpOnly e SameSite=Lax, guardada no PostgreSQL.
- Proteção CSRF no modelo de página única e limite de tentativas em login, cadastro, redefinição, exportação e escrita na API.
- Identidade sempre vinda da sessão; toda consulta filtrada pela conta autenticada, sem rota administrativa.
- Token de redefinição aleatório, guardado só como hash SHA-256, de uso único e com validade curta.
- Cabeçalhos de segurança (CSP restritiva, `no-store` na API, Permissions-Policy, Referrer-Policy) e erros sem detalhe interno.
- Foto de perfil recodificada no servidor, sem metadados.
- Exportação dos próprios dados e exclusão da conta com confirmação de senha, no perfil.
- Dependências acompanhadas pelo Dependabot e testes automatizados no CI.

Detalhes e limitações conhecidas estão em [docs/SEGURANCA.md](docs/SEGURANCA.md).
