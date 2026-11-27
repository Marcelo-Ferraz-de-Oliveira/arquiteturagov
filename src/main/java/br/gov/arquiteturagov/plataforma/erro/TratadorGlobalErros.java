package br.gov.arquiteturagov.plataforma.erro;

import java.time.Instant;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;

/** Converte exceções em {@link ErroResposta}, sem expor detalhes internos ao cliente. */
@Slf4j
@RestControllerAdvice
public class TratadorGlobalErros {

    @ExceptionHandler(RegraNegocioException.class)
    ResponseEntity<ErroResposta> regraNegocio(RegraNegocioException e, HttpServletRequest requisicao) {
        return resposta(HttpStatus.UNPROCESSABLE_CONTENT, e.getMessage(), requisicao, List.of());
    }

    @ExceptionHandler(RecursoNaoEncontradoException.class)
    ResponseEntity<ErroResposta> naoEncontrado(RecursoNaoEncontradoException e, HttpServletRequest requisicao) {
        return resposta(HttpStatus.NOT_FOUND, e.getMessage(), requisicao, List.of());
    }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ErroResposta> acessoNegado(AccessDeniedException e, HttpServletRequest requisicao) {
        return resposta(HttpStatus.FORBIDDEN, "Acesso negado", requisicao, List.of());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ErroResposta> validacao(MethodArgumentNotValidException e, HttpServletRequest requisicao) {
        List<ErroResposta.CampoInvalido> campos = e.getBindingResult().getFieldErrors().stream()
                .map(erro -> new ErroResposta.CampoInvalido(erro.getField(), erro.getDefaultMessage()))
                .toList();
        return resposta(HttpStatus.BAD_REQUEST, "Dados inválidos", requisicao, campos);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ErroResposta> corpoInvalido(HttpMessageNotReadableException e, HttpServletRequest requisicao) {
        return resposta(HttpStatus.BAD_REQUEST, "Corpo da requisição inválido", requisicao, List.of());
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ErroResposta> inesperado(Exception e, HttpServletRequest requisicao) {
        log.error("Erro inesperado em {} {}", requisicao.getMethod(), requisicao.getRequestURI(), e);
        return resposta(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno", requisicao, List.of());
    }

    private static ResponseEntity<ErroResposta> resposta(HttpStatus status, String mensagem,
            HttpServletRequest requisicao, List<ErroResposta.CampoInvalido> campos) {
        ErroResposta corpo = new ErroResposta(Instant.now(), status.value(), status.getReasonPhrase(), mensagem,
                requisicao.getRequestURI(), campos);
        return ResponseEntity.status(status).body(corpo);
    }
}
