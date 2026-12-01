package br.gov.arquiteturagov.plataforma.seguranca;

/**
 * Autoridades reconhecidas pela API.
 *
 * <p>{@link #CIDADAO} é concedida a todo usuário autenticado. As demais vêm dos papéis do realm no
 * token do Keycloak (claim {@code realm_access.roles}), com o nome exato da autoridade.
 */
public final class Autoridades {

    public static final String CIDADAO = "CIDADAO";
    public static final String IPTU_ANALISTA = "IPTU_ANALISTA";
    public static final String CRECHE_ANALISTA = "CRECHE_ANALISTA";

    private Autoridades() {
    }
}
