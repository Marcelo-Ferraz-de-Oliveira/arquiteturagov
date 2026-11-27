package br.gov.arquiteturagov.plataforma.fila;

/**
 * O serviço remoto pode ter executado a operação sem confirmar (por exemplo, tempo esgotado depois do
 * envio). Repetir poderia duplicar o efeito, então a tarefa fica incerta até verificação humana.
 */
public class ResultadoIncertoException extends Exception {

    public ResultadoIncertoException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
