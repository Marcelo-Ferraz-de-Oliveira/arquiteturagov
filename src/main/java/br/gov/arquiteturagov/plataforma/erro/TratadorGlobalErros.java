package br.gov.arquiteturagov.plataforma.erro;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;

/** Converte exceções em {@link ProblemDetail} (RFC 9457), sem expor detalhes internos ao cliente. */
@Slf4j
@RestControllerAdvice
public class TratadorGlobalErros {

    @ExceptionHandler(RegraNegocioException.class)
    ResponseEntity<ProblemDetail> regraNegocio(RegraNegocioException e, HttpServletRequest requisicao) {
        return resposta(HttpStatus.UNPROCESSABLE_CONTENT, e.getMessage(), requisicao, List.of());
    }

    @ExceptionHandler(RecursoNaoEncontradoException.class)
    ResponseEntity<ProblemDetail> naoEncontrado(RecursoNaoEncontradoException e, HttpServletRequest requisicao) {
        return resposta(HttpStatus.NOT_FOUND, e.getMessage(), requisicao, List.of());
    }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ProblemDetail> acessoNegado(AccessDeniedException e, HttpServletRequest requisicao) {
        return resposta(HttpStatus.FORBIDDEN, "Acesso negado", requisicao, List.of());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ProblemDetail> validacao(MethodArgumentNotValidException e, HttpServletRequest requisicao) {
        List<CampoInvalido> campos = e.getBindingResult().getFieldErrors().stream()
                .map(erro -> new CampoInvalido(erro.getField(), erro.getDefaultMessage()))
                .toList();
        return resposta(HttpStatus.BAD_REQUEST, "Dados inválidos", requisicao, campos);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ProblemDetail> corpoInvalido(HttpMessageNotReadableException e, HttpServletRequest requisicao) {
        return resposta(HttpStatus.BAD_REQUEST, "Corpo da requisição inválido", requisicao, List.of());
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ProblemDetail> inesperado(Exception e, HttpServletRequest requisicao) {
        log.error("Erro inesperado em {} {}", requisicao.getMethod(), requisicao.getRequestURI(), e);
        return resposta(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno", requisicao, List.of());
    }

    private static ResponseEntity<ProblemDetail> resposta(HttpStatus status, String detalhe,
            HttpServletRequest requisicao, List<CampoInvalido> campos) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(status, detalhe);
        problema.setProperty("caminho", requisicao.getRequestURI());
        if (!campos.isEmpty()) {
            problema.setProperty("campos", campos);
        }
        return ResponseEntity.status(status).body(problema);
    }

    /** Campo com erro de validação, incluído na propriedade {@code campos} do problema. */
    record CampoInvalido(String campo, String mensagem) {
    }
}
