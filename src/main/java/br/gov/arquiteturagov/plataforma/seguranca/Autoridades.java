package br.gov.arquiteturagov.plataforma.seguranca;

/**
 * Autoridades reconhecidas pela API.
 *
 * <p>{@link #CIDADAO} é concedida a todo usuário autenticado. As demais vêm do claim {@code perfis} do
 * JWT e só valem para a unidade informada no cabeçalho {@link FiltroUnidadeAtiva#CABECALHO}.
 */
public final class Autoridades {

    public static final String CIDADAO = "CIDADAO";
    public static final String IPTU_ANALISTA = "IPTU_ANALISTA";
    public static final String CRECHE_ANALISTA = "CRECHE_ANALISTA";

    private Autoridades() {
    }
}
