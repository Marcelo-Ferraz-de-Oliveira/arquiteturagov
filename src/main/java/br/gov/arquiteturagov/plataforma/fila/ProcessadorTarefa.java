package br.gov.arquiteturagov.plataforma.fila;

/**
 * Processa um tipo de tarefa em duas fases.
 *
 * <ol>
 * <li>{@link #executar} faz o trabalho demorado ou remoto (chamada a serviço externo, envio de e-mail)
 * <b>fora de transação</b>, para não prender conexões do banco durante a espera.</li>
 * <li>{@link #registrarSucesso} grava o resultado no domínio <b>na mesma transação</b> que conclui a
 * tarefa. Se a reserva tiver expirado (outra instância assumiu), nada é gravado.</li>
 * </ol>
 *
 * <p>Exceções em {@link #executar} definem o destino da tarefa:
 * {@link FalhaDefinitivaException} encerra sem novas tentativas; {@link ResultadoIncertoException} marca
 * a tarefa como incerta, para verificação humana; qualquer outra exceção agenda nova tentativa até o
 * limite configurado.
 *
 * @param <R> resultado da execução
 */
public interface ProcessadorTarefa<R> {

    String tipo();

    R executar(TarefaReservada tarefa) throws Exception;

    void registrarSucesso(TarefaReservada tarefa, R resultado);

    /** Chamado na transação que encerra a tarefa com erro, após esgotar as tentativas ou em falha definitiva. */
    default void registrarFalhaDefinitiva(TarefaReservada tarefa, String erro) {
    }

    /** Chamado na transação que marca a tarefa como incerta. */
    default void registrarIncerteza(TarefaReservada tarefa, String erro) {
    }
}
