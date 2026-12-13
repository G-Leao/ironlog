# IRON.LOG — Etapa 2, parte 1

Requisitos: JDK 25, Maven, Docker.

    docker compose up -d
    cd backend
    mvn test
    COOKIE_SECURE=false mvn spring-boot:run

Pendente na Etapa 2: limite de tentativas de login, recuperação de senha, edição de perfil e foto,
disponibilidade semanal, frontend responsivo.
