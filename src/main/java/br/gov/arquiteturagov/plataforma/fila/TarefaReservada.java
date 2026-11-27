package br.gov.arquiteturagov.plataforma.fila;

import java.util.UUID;

/**
 * Tarefa reservada por uma instância da aplicação.
 *
 * @param id        identificador da tarefa
 * @param tipo      tipo, que seleciona o {@link ProcessadorTarefa}
 * @param payload   dados da tarefa em JSON
 * @param token     token da reserva; só quem o possui pode concluir a tarefa
 * @param tentativa número desta tentativa (1 na primeira)
 */
public record TarefaReservada(UUID id, String tipo, String payload, UUID token, int tentativa) {
}
