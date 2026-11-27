package br.gov.arquiteturagov.plataforma.seguranca;

/**
 * Dados do usuário extraídos do JWT. Não há cadastro local de usuários: o provedor de identidade é a
 * fonte única desses dados.
 */
public record UsuarioAutenticado(String id, String nome, String email, String cpf, String unidadeAtiva) {
}
