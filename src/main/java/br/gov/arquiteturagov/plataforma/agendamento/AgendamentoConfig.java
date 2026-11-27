package br.gov.arquiteturagov.plataforma.agendamento;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Liga as rotinas agendadas ({@code @Scheduled}). Pode ser desligado com
 * {@code app.agendamentos.habilitados=false}, como nos testes, que acionam as rotinas diretamente.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "app.agendamentos.habilitados", havingValue = "true", matchIfMissing = true)
public class AgendamentoConfig {
}
