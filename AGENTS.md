# Instruções para agentes de IA

API em monólito modular (Java 25, Spring Boot 4) para sistemas administrativos de órgãos públicos. Visão geral, estrutura e mapa de padrões: [README.md](README.md). Leia o README do módulo antes de alterá-lo (`src/main/java/br/gov/arquiteturagov/modulos/<modulo>/README.md`).

## Comandos

```bash
./gradlew build                                  # compila e roda todos os testes (exige Docker)
./gradlew test --tests '*RegrasIptuTest'         # uma classe de teste
./gradlew bootRun                                # executa a API (precisa de PostgreSQL, OIDC, S3 e SMTP)
```

## Regras

### Módulos e dados
- Cada módulo tem banco, pool e gerenciador de transações próprios. Use sempre `@Transactional(<Modulo>Banco.TRANSACOES)`; nunca `@Transactional` sem qualificador.
- Um módulo não acessa entidades, repositórios nem tabelas de outro. Se precisar de dados de outro módulo, chame o serviço público dele, fora da transação do seu banco.
- Beans de infraestrutura por módulo são injetados por nome: `@Qualifier("iptuFila")`, `@Qualifier("crecheRegistroAcoes")` etc.
- Não introduza cache (Redis etc.), broker (RabbitMQ, Kafka) nem outro componente de infraestrutura sem pedido explícito. A proposta é manter todo o estado no banco relacional.
- O Hibernate só valida o esquema (`ddl-auto=validate`). Toda entidade ou coluna nova exige changeset Liquibase em `src/main/resources/db/<modulo>/`, incluído no `changelog-mestre.yaml`. Entidade `@Audited` exige também a tabela `<tabela>_aud` (colunas da entidade, menos as `@NotAudited`, mais `rev BIGINT` e `revtype SMALLINT`, PK `(id, rev)`).
- Nunca altere um changeset já existente; crie outro.

### Regras de negócio
- Organize por funcionalidade: entidade, repositório, serviço, controlador, `*Dtos` e, se houver filtros, `*Specs` no mesmo pacote.
- Mudança de situação só por método da entidade que valida a transição no enum de situação (`validarTransicao`). Não exponha setter de situação.
- Cálculos e critérios ficam em classes puras, sem Spring e sem banco, com teste unitário (veja `CalculadoraIptu` e `ClassificadorFilaEspera`).
- Parâmetros definidos em norma (alíquotas, limites, prazos) ficam em tabela ou em `app.<modulo>.*`, nunca fixos no código.
- Toda decisão administrativa registra `RegistroAcoes.registrar(...)` com o estado anterior.

### Integrações e processamento assíncrono
- Nunca chame serviço externo (HTTP, e-mail, IA) dentro de transação. Enfileire com `FilaPersistente.enfileirar` na transação da regra, usando chave de idempotência determinística, e implemente um `ProcessadorTarefa` anotado com `@Qualifier(<Modulo>Banco.MODULO)`.
- No processador, `executar` faz a chamada remota; `registrarSucesso`, `registrarFalhaDefinitiva` e `registrarIncerteza` gravam o resultado no domínio.
- Adaptadores traduzem erros: recusa do serviço vira `FalhaDefinitivaException`; possível efeito sem confirmação vira `ResultadoIncertoException`; falha transitória vira exceção comum.
- O domínio depende só da interface (gateway). Implementação simulada deve impedir a inicialização no perfil `producao`.
- Rotina agendada de calendário roda dentro de `BloqueioAgendamento.executar(...)`, para não repetir em várias réplicas.

### Segurança e dados pessoais
- Autorização por `@PreAuthorize("hasAuthority('...')")`. Todo autenticado é `CIDADAO`; os papéis do realm do Keycloak (claim `realm_access.roles`) viram autoridades com o mesmo nome. Não há seleção de unidade.
- Cidadão só enxerga os próprios registros. Para recurso alheio, devolva 404 (`RecursoNaoEncontradoException`), não 403.
- Rotas sem login ficam apenas sob `/api/v1/public/**` e não devolvem dados pessoais.
- Nunca registre em log CPF, nome, e-mail, token, senha ou corpo de requisição ou de resposta de serviço externo.
- Documentos chegam por URL pré-assinada; antes de associar uma chave, chame `ArmazenamentoDocumentos.exigirExistencia`.
- Erros de negócio usam `RegraNegocioException` (422); não monte respostas de erro manualmente.

## Armadilhas conhecidas

- **Jackson 3:** os pacotes são `tools.jackson.*` (ex.: `tools.jackson.databind.json.JsonMapper`). Só as anotações continuam em `com.fasterxml.jackson.annotation`.
- **`WebClient.Builder`** não é configurado automaticamente no Boot 4. Injete `ObjectProvider<WebClient.Builder>` e use `getIfAvailable(WebClient::builder)`.
- **CORS:** o bean deve se chamar `corsConfigurationSource`; outro nome gera conflito com o do Spring MVC.
- **Liquibase YAML inline:** tipos com vírgula precisam de aspas: `type: "NUMERIC(15,2)"`.
- **Nomes de colunas:** a estratégia é `PhysicalNamingStrategySnakeCaseImpl` (campo `valorVenal` → coluna `valor_venal`).
- **Testcontainers com Docker 25+:** depende de `systemProperty 'api.version', '1.44'` no `build.gradle`. Não remova.
- **Testes de integração** estendem `TesteIntegracaoBase`, que desliga os agendadores e o indicador de saúde do e-mail e substitui `JwtDecoder`, `ArmazenamentoDocumentos` e `JavaMailSender`. Para processar a fila no teste, reserve com `fila.reservar(...)` e chame `despachante.processar(...)`.
- **Build da imagem atrás de proxy:** o Gradle ignora `http_proxy`; use `--build-arg GRADLE_OPTS="-Dhttps.proxyHost=... -Dhttps.proxyPort=..."`.

## Critério de pronto

1. `./gradlew build` passa sem erros.
2. Regra nova em classe pura tem teste unitário; fluxo novo tem teste de integração pela API (`MockMvc`), incluindo o caso de acesso negado.
3. Mudança de esquema tem changeset novo e passa na validação do Hibernate.
4. README do módulo atualizado quando muda um fluxo, e README do projeto quando muda um padrão.
