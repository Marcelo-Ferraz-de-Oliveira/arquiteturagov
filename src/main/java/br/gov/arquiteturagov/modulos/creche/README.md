# Módulo Creche

- **Banco:** `creche` (`app.bancos.creche`), migrado pelo Liquibase em `db/creche/changelog-mestre.yaml`. Independente do banco do IPTU.
- **Transações:** `@Transactional(CrecheBanco.TRANSACOES)`.
- **Rotas:** `/api/v1/creche/**` e, sem login, `/api/v1/public/creche/**`. Analistas atuam com `X-Unidade-Ativa` de uma unidade em que tenham o papel `CRECHE_ANALISTA`.

## Fluxos

1. **Unidades** (analista): cadastro com número de vagas.
2. **Inscrição** (responsável): criança até `app.creche.idade-maxima-meses`, uma inscrição ativa por criança, comprovante verificado no armazenamento. Gera protocolo não sequencial.
3. **Análise** (analista): `AGUARDANDO_ANALISE → NA_FILA | INDEFERIDA`.
4. **Classificação**: `ClassificadorFilaEspera` pontua por renda per capita e irmão na unidade; empate pela data de inscrição. Recalculada a cada deferimento, desistência e convocação, e toda madrugada.
5. **Convocação** (analista): convoca as primeiras posições até o limite de vagas livres e grava, na mesma transação, a tarefa `CRECHE_EMAIL_CONVOCACAO`. Convocações vencidas são encerradas pela rotina noturna.
6. **Consulta pública** por protocolo: situação, unidade, posição e prazo, sem dados pessoais.

A posição na fila não é auditada pelo Envers, pois muda sem decisão de ninguém; decisões ficam na trilha de ações e nas versões da inscrição.
