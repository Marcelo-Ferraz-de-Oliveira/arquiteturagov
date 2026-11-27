package br.gov.arquiteturagov.plataforma.fila;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.core.task.TaskRejectedException;
import org.springframework.transaction.support.TransactionTemplate;

import lombok.extern.slf4j.Slf4j;

/**
 * Reserva tarefas da {@link FilaPersistente} de um módulo e as entrega a um pool limitado de threads.
 *
 * <p>O módulo chama {@link #despachar()} periodicamente (por exemplo, a cada 5 segundos). Tarefas
 * recusadas pelo pool continuam reservadas e voltam à fila quando a reserva expira.
 */
@Slf4j
public class DespachanteFila {

    private final String modulo;
    private final FilaPersistente fila;
    private final TransactionTemplate transacao;
    private final Executor executor;
    private final Map<String, ProcessadorTarefa<?>> processadores;
    private final int lote;
    private final Duration prazoReserva;
    private final Duration esperaBase;

    public DespachanteFila(String modulo, FilaPersistente fila, TransactionTemplate transacao, Executor executor,
            List<? extends ProcessadorTarefa<?>> processadores, int lote, Duration prazoReserva, Duration esperaBase) {
        this.modulo = modulo;
        this.fila = fila;
        this.transacao = transacao;
        this.executor = executor;
        this.processadores = processadores.stream()
                .collect(Collectors.toUnmodifiableMap(ProcessadorTarefa::tipo, Function.identity()));
        this.lote = lote;
        this.prazoReserva = prazoReserva;
        this.esperaBase = esperaBase;
    }

    public void despachar() {
        List<TarefaReservada> reservadas = transacao.execute(status -> fila.reservar(lote, prazoReserva));
        for (TarefaReservada tarefa : reservadas) {
            try {
                executor.execute(() -> processar(tarefa));
            } catch (TaskRejectedException e) {
                log.debug("[{}] Pool cheio; tarefa {} volta à fila quando a reserva expirar", modulo, tarefa.id());
            }
        }
    }

    /** Processa uma tarefa já reservada. Público para permitir execução síncrona em testes. */
    @SuppressWarnings({ "rawtypes", "unchecked" })
    public void processar(TarefaReservada tarefa) {
        ProcessadorTarefa processador = processadores.get(tarefa.tipo());
        if (processador == null) {
            transacao.executeWithoutResult(s -> fila.marcarErro(tarefa, "Tipo de tarefa sem processador"));
            return;
        }
        Object resultado;
        try {
            resultado = processador.executar(tarefa);
        } catch (FalhaDefinitivaException e) {
            log.warn("[{}] Falha definitiva na tarefa {} ({}): {}", modulo, tarefa.id(), tarefa.tipo(), e.getMessage());
            transacao.executeWithoutResult(s -> {
                if (fila.marcarErro(tarefa, e.getMessage())) {
                    processador.registrarFalhaDefinitiva(tarefa, e.getMessage());
                }
            });
            return;
        } catch (ResultadoIncertoException e) {
            log.warn("[{}] Resultado incerto na tarefa {} ({}): {}", modulo, tarefa.id(), tarefa.tipo(), e.getMessage());
            transacao.executeWithoutResult(s -> {
                if (fila.marcarIncerta(tarefa, e.getMessage())) {
                    processador.registrarIncerteza(tarefa, e.getMessage());
                }
            });
            return;
        } catch (Exception e) {
            String erro = e.getClass().getSimpleName() + ": " + e.getMessage();
            log.warn("[{}] Falha na tentativa {} da tarefa {} ({}): {}", modulo, tarefa.tentativa(), tarefa.id(),
                    tarefa.tipo(), erro);
            transacao.executeWithoutResult(s -> {
                if (fila.registrarFalha(tarefa, erro, esperaBase)) {
                    processador.registrarFalhaDefinitiva(tarefa, erro);
                }
            });
            return;
        }

        Object resultadoFinal = resultado;
        transacao.executeWithoutResult(s -> {
            if (fila.concluir(tarefa)) {
                processador.registrarSucesso(tarefa, resultadoFinal);
            } else {
                log.warn("[{}] Reserva da tarefa {} expirou; resultado descartado", modulo, tarefa.id());
            }
        });
    }
}
