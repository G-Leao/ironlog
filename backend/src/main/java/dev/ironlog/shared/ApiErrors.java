package dev.ironlog.shared;

import java.time.DateTimeException;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
class ApiErrors extends ResponseEntityExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(ApiErrors.class);

    // Erro inesperado: o cliente recebe só um código de referência, o detalhe fica no log.
    @ExceptionHandler(Exception.class)
    ProblemDetail unexpected(Exception e) {
        var ref = UUID.randomUUID().toString().substring(0, 8);
        log.error("error.unexpected ref={}", ref, e);
        return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno. Código de referência: " + ref);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail conflict() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Não foi possível concluir a operação.");
    }

    @ExceptionHandler(DateTimeException.class)
    ProblemDetail badTimezone() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Fuso horário inválido.");
    }
}
