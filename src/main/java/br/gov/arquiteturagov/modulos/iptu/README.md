# Módulo IPTU

- **Banco:** `iptu` (`app.bancos.iptu`), migrado pelo Liquibase em `db/iptu/changelog-mestre.yaml`.
- **Transações:** `@Transactional(IptuBanco.TRANSACOES)`. O banco guarda também a fila, os bloqueios, a trilha de ações e as revisões do Envers do módulo.
- **Rotas:** `/api/v1/iptu/**`. Analistas atuam com `X-Unidade-Ativa` de uma unidade em que tenham o papel `IPTU_ANALISTA`.

## Fluxos

1. **Cadastro de imóvel** (analista).
2. **Lançamento do exercício** (analista ou rotina de 2 de janeiro): para cada imóvel sem lançamento, aplica a alíquota da faixa do valor venal (`faixa_aliquota`, por exercício e finalidade). Pode ser repetido sem duplicar.
3. **Guia de pagamento** (proprietário): grava a guia `SOLICITADA` e a tarefa `IPTU_EMISSAO_GUIA` na mesma transação. O `ProcessadorEmissaoGuia` chama o emissor fora de transação e grava `EMITIDA`, `ERRO` ou `INCERTA`. Guias emitidas, em emissão ou incertas são devolvidas em vez de gerar outra cobrança.
4. **Isenção** (proprietário abre; analista defere ou indefere): `EM_ANALISE → DEFERIDO | INDEFERIDO | CANCELADO`. O deferimento marca o lançamento como isento. Versões em `GET /isencoes/{id}/versoes`.

## Integração

`EmissorGuiasGateway`, com `EmissorGuiasHttp` (`app.iptu.emissor-guias.modo=HTTP`) e `EmissorGuiasSimulado` (padrão em desenvolvimento, proibido no perfil `producao`). O nosso número (`IPTU-<id>`) é enviado como `Idempotency-Key`.
