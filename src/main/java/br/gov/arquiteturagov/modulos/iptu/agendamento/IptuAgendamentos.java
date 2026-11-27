package br.gov.arquiteturagov.modulos.iptu.agendamento;

import java.time.Duration;
import java.time.LocalDate;
import java.time.Year;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import br.gov.arquiteturagov.modulos.iptu.lancamento.LancamentoService;
import br.gov.arquiteturagov.plataforma.agendamento.BloqueioAgendamento;
import br.gov.arquiteturagov.plataforma.fila.DespachanteFila;
import lombok.extern.slf4j.Slf4j;

/** Rotinas agendadas do IPTU. Rotinas de calendário usam bloqueio no banco para rodar em uma só réplica. */
@Slf4j
@Component
public class IptuAgendamentos {

    private final DespachanteFila despachante;
    private final BloqueioAgendamento bloqueio;
    private final LancamentoService lancamentos;

    public IptuAgendamentos(@Qualifier("iptuDespachante") DespachanteFila despachante,
            @Qualifier("iptuBloqueioAgendamento") BloqueioAgendamento bloqueio, LancamentoService lancamentos) {
        this.despachante = despachante;
        this.bloqueio = bloqueio;
        this.lancamentos = lancamentos;
    }

    /** Consome a fila do módulo. Todas as réplicas participam; a reserva evita processamento duplicado. */
    @Scheduled(fixedDelayString = "${app.iptu.fila.intervalo-ms:5000}")
    public void despacharFila() {
        despachante.despachar();
    }

    /** Lança automaticamente o exercício em 2 de janeiro, às 2h. */
    @Scheduled(cron = "0 0 2 2 1 *", zone = "America/Sao_Paulo")
    public void lancarExercicio() {
        int exercicio = Year.now().getValue();
        bloqueio.executar("iptu-lancamento-exercicio", Duration.ofMinutes(10), Duration.ofHours(2), () -> {
            int criados = lancamentos.lancarExercicio(exercicio, LocalDate.of(exercicio, 3, 31));
            log.info("Lançamento automático do exercício {}: {} lançamento(s)", exercicio, criados);
        });
    }
}
