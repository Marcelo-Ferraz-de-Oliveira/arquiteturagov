package br.gov.arquiteturagov.plataforma.fila;

/** Falha que não se resolve tentando de novo, como uma recusa do serviço remoto por dados inválidos. */
public class FalhaDefinitivaException extends Exception {

    public FalhaDefinitivaException(String mensagem) {
        super(mensagem);
    }
}
