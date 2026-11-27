package br.gov.arquiteturagov.modulos.creche.agendamento;

import java.time.Duration;
import java.time.LocalDate;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import br.gov.arquiteturagov.modulos.creche.inscricao.FilaEsperaService;
import br.gov.arquiteturagov.plataforma.agendamento.BloqueioAgendamento;
import br.gov.arquiteturagov.plataforma.fila.DespachanteFila;
import lombok.extern.slf4j.Slf4j;

/** Rotinas agendadas do módulo Creche. */
@Slf4j
@Component
public class CrecheAgendamentos {

    private final DespachanteFila despachante;
    private final BloqueioAgendamento bloqueio;
    private final FilaEsperaService filaEspera;

    public CrecheAgendamentos(@Qualifier("crecheDespachante") DespachanteFila despachante,
            @Qualifier("crecheBloqueioAgendamento") BloqueioAgendamento bloqueio, FilaEsperaService filaEspera) {
        this.despachante = despachante;
        this.bloqueio = bloqueio;
        this.filaEspera = filaEspera;
    }

    @Scheduled(fixedDelayString = "${app.creche.fila.intervalo-ms:5000}")
    public void despacharFila() {
        despachante.despachar();
    }

    /** Toda madrugada: expira convocações vencidas e reclassifica as filas, em uma única réplica. */
    @Scheduled(cron = "0 30 1 * * *", zone = "America/Sao_Paulo")
    public void manutencaoNoturna() {
        bloqueio.executar("creche-manutencao-noturna", Duration.ofMinutes(10), Duration.ofHours(1), () -> {
            int expiradas = filaEspera.expirarConvocacoes(LocalDate.now());
            filaEspera.reclassificarTodas();
            log.info("Manutenção noturna da fila de creches: {} convocação(ões) expirada(s)", expiradas);
        });
    }
}
