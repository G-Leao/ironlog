package dev.ironlog.shared;

import java.time.DateTimeException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
class ApiErrors extends ResponseEntityExceptionHandler {
    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail conflict() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Não foi possível concluir a operação.");
    }

    @ExceptionHandler(DateTimeException.class)
    ProblemDetail badTimezone() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Fuso horário inválido.");
    }
}
