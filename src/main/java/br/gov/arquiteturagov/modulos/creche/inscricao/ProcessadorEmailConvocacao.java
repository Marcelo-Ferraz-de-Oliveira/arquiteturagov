package br.gov.arquiteturagov.modulos.creche.inscricao;

import java.time.format.DateTimeFormatter;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import br.gov.arquiteturagov.modulos.creche.configuracao.CrecheBanco;
import br.gov.arquiteturagov.modulos.creche.configuracao.PropriedadesCreche;
import br.gov.arquiteturagov.plataforma.fila.ProcessadorTarefa;
import br.gov.arquiteturagov.plataforma.fila.TarefaReservada;
import tools.jackson.databind.json.JsonMapper;

/**
 * Envia o e-mail de convocação. A tarefa é criada na mesma transação da convocação; se o servidor de
 * e-mail estiver fora, a fila tenta de novo mais tarde.
 */
@Component
@Qualifier(CrecheBanco.MODULO)
public class ProcessadorEmailConvocacao implements ProcessadorTarefa<Void> {

    public static final String TIPO = "CRECHE_EMAIL_CONVOCACAO";
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final InscricaoRepository inscricoes;
    private final JavaMailSender email;
    private final TransactionTemplate transacao;
    private final PropriedadesCreche propriedades;
    private final JsonMapper json;

    public ProcessadorEmailConvocacao(InscricaoRepository inscricoes, JavaMailSender email,
            @Qualifier(CrecheBanco.TEMPLATE_TRANSACAO) TransactionTemplate transacao, PropriedadesCreche propriedades,
            JsonMapper json) {
        this.inscricoes = inscricoes;
        this.email = email;
        this.transacao = transacao;
        this.propriedades = propriedades;
        this.json = json;
    }

    @Override
    public String tipo() {
        return TIPO;
    }

    @Override
    public Void executar(TarefaReservada tarefa) {
        SimpleMailMessage mensagem = transacao.execute(status -> {
            Inscricao inscricao = buscar(tarefa);
            SimpleMailMessage m = new SimpleMailMessage();
            m.setFrom(propriedades.remetenteEmail());
            m.setTo(inscricao.getEmailResponsavel());
            m.setSubject("Convocação para matrícula em creche - protocolo " + inscricao.getProtocolo());
            m.setText("""
                    Prezado(a) %s,

                    A inscrição %s foi convocada para matrícula na unidade %s.
                    Compareça à unidade com os documentos da criança até %s.

                    Esta é uma mensagem automática.
                    """.formatted(inscricao.getNomeResponsavel(), inscricao.getProtocolo(),
                    inscricao.getUnidade().getNome(), inscricao.getPrazoMatricula().format(DATA)));
            return m;
        });
        email.send(mensagem);
        return null;
    }

    @Override
    public void registrarSucesso(TarefaReservada tarefa, Void resultado) {
        buscar(tarefa).registrarNotificacao();
    }

    private Inscricao buscar(TarefaReservada tarefa) {
        long id = json.readTree(tarefa.payload()).get("inscricaoId").asLong();
        return inscricoes.findById(id).orElseThrow();
    }
}
