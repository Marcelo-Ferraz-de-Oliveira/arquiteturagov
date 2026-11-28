# Arquitetura Gov

Implementação de referência de uma **API modular para sistemas administrativos de órgãos públicos**. Acompanha o artigo *Arquitetura de referência para APIs de sistemas administrativos de órgãos públicos: uma proposta baseada em monólito modular*.

Dois serviços comuns de prefeitura servem de exemplo, cada um com seu próprio banco de dados:

| Módulo | O que faz | Banco |
| --- | --- | --- |
| **IPTU** | Cadastro de imóveis, lançamento anual com alíquotas por faixa, guia de pagamento emitida de forma assíncrona e pedido de isenção | `iptu` |
| **Creche** | Unidades, inscrição na fila de espera, classificação por renda, convocação limitada às vagas, e-mail de convocação e consulta pública por protocolo | `creche` |

## Princípios

- **Monólito modular.** Um único artefato, com módulos de fronteiras explícitas: cada um tem pacote, prefixo de rota, banco, *pool* de conexões e gerenciador de transações próprios. Não há banco "primário": um `@Transactional` sem qualificador falha na inicialização.
- **Tudo no banco relacional, sem *cache* nem *broker*.** Fila de tarefas, e-mails pendentes, bloqueios das rotinas agendadas, trilha de ações e histórico do Envers ficam no banco de cada módulo e participam das mesmas transações das regras de negócio. O volume típico de sistemas administrativos permite isso, e a pilha fica menor. *Cache* ou *broker* só entram quando medições mostrarem necessidade.
- **Sem estado em memória.** A sessão está no JWT; filas e bloqueios estão no banco. A aplicação pode rodar em contêineres com várias réplicas.
- **Regras como máquinas de estado auditadas.** Transições validadas no domínio, registro de ações com estado anterior e versões com autor pelo Hibernate Envers.
- **Integrações atrás de interfaces.** O domínio depende de *gateways*; os adaptadores tratam protocolo, tempo limite e tradução de erros, e distinguem falha transitória, falha definitiva e resultado incerto.

## Tecnologias

| Camada | Tecnologia | Finalidade |
| --- | --- | --- |
| Linguagem e construção | Java 25, Gradle, Lombok | Linguagem, construção do artefato e redução de código repetitivo |
| Aplicação | Spring Boot 4, Spring Web MVC, Bean Validation, Jackson, Springdoc OpenAPI | API REST, validação de entrada, JSON e documentação em `/swagger-ui.html` |
| Persistência | PostgreSQL, Spring Data JPA, Hibernate, Hibernate Envers, Liquibase | Dados, filtros dinâmicos, histórico de versões e migrações por módulo |
| Segurança | Spring Security (OAuth2 Resource Server) | Validação local do JWT de qualquer provedor OpenID Connect (por exemplo, Keycloak) e autorização por papéis |
| Arquivos | Armazenamento S3 (por exemplo, MinIO) e AWS SDK | Envio direto de documentos por URL pré-assinada |
| Integrações | Spring WebClient, Spring Mail | Chamadas HTTP com tempo limite e envio de e-mail |
| Processamento | Spring Scheduling e *thread pools* | Consumo das filas e rotinas agendadas com bloqueio no banco |
| Testes | JUnit 5, Testcontainers, MockWebServer | Testes unitários e de integração com PostgreSQL real |
| Observabilidade | Spring Boot Actuator, Micrometer Prometheus, Logback | Saúde, métricas com percentis de latência e *logs* |

## Estrutura

```text
src/main/java/br/gov/arquiteturagov
├── ArquiteturaGovApplication.java
├── plataforma/                     infraestrutura comum, sem regra de negócio
│   ├── seguranca/                  JWT, unidade ativa, usuário atual
│   ├── persistencia/               fábrica de DataSource, EntityManagerFactory, transações e Liquibase por módulo
│   ├── auditoria/                  revisão do Envers com autor e trilha de ações de negócio
│   ├── fila/                       fila persistente, despachante e contrato dos processadores
│   ├── agendamento/                bloqueio de rotinas agendadas entre réplicas
│   ├── documento/                  URL pré-assinada e verificação de documentos no S3
│   └── erro/                       exceções de negócio e resposta de erro única
└── modulos/
    ├── iptu/                       um pacote por funcionalidade
    │   ├── configuracao/           banco do módulo, integrações e propriedades
    │   ├── imovel/  lancamento/  isencao/  guia/
    │   ├── integracao/             gateway do emissor de guias: HTTP e simulado
    │   └── agendamento/
    └── creche/
        ├── configuracao/
        ├── unidade/  inscricao/  classificacao/
        └── agendamento/

src/main/resources/db
├── plataforma/                     tabelas de infraestrutura, incluídas no banco de cada módulo
├── iptu/                           changelog do banco iptu
└── creche/                         changelog do banco creche
```

Em cada funcionalidade: entidade, repositório, serviço transacional, controlador, DTOs (`*Dtos`) e, quando há listagem com filtros, `*Specs`. Cálculos ficam em classes puras, testáveis sem banco (`CalculadoraIptu`, `ClassificadorFilaEspera`). Funcionalidades sem regra própria podem dispensar o serviço (`UnidadeEducacionalController`).

## Como os padrões aparecem no código

| Padrão | Onde |
| --- | --- |
| Banco por módulo com transações explícitas | `IptuBancoConfig`, `CrecheBancoConfig`, `FabricaBancoModulo` |
| Máquina de estados | `SituacaoPedidoIsencao`, `SituacaoInscricao`, `GuiaPagamento.Situacao` |
| Trilha de ações + Envers | `RegistroAcoes`, `RevisaoBase`, `AutorRevisaoListener`, `GET /api/v1/iptu/isencoes/{id}/versoes` |
| Fila persistente (*transactional outbox*, idempotência, reserva com prazo, `SKIP LOCKED`) | `FilaPersistente`, `DespachanteFila`, `GuiaService.solicitar`, `FilaEsperaService.convocar` |
| Chamada remota fora de transação, resultado gravado na conclusão | `ProcessadorTarefa`, `ProcessadorEmissaoGuia` |
| Falha transitória × definitiva × incerta | `EmissorGuiasHttp`, `FalhaDefinitivaException`, `ResultadoIncertoException` |
| Bloqueio de rotina agendada entre réplicas | `BloqueioAgendamento`, `IptuAgendamentos`, `CrecheAgendamentos` |
| Integração simulada proibida em produção | `IptuIntegracaoConfig` (perfil `producao`) |
| Papéis restritos à unidade ativa | `FiltroUnidadeAtiva` (cabeçalho `X-Unidade-Ativa`, claim `perfis`) |
| Documentos sem passar pela API | `ArmazenamentoDocumentos`, `POST /api/v1/documentos/url-envio` |
| Rotas públicas sob prefixo único | `/api/v1/public/**`, `ConsultaPublicaInscricaoController` |
| Erro padronizado (RFC 9457) | `TratadorGlobalErros` (devolve `ProblemDetail`; campos de validação em `campos`) |

## Segurança e perfis

O JWT deve trazer `sub`, `name`, `email`, `cpf` e o claim `perfis`, com os papéis por unidade:

```json
{ "perfis": { "FAZENDA": ["IPTU_ANALISTA"], "EDUCACAO": ["CRECHE_ANALISTA"] } }
```

Todo usuário autenticado é `CIDADAO`. Para agir como analista, o cliente envia `X-Unidade-Ativa: FAZENDA`, e só os papéis dessa unidade passam a valer. Uma unidade que não consta do token é recusada com 403. Cidadãos só enxergam os próprios registros; para os demais, o recurso "não existe" (404).

## Executar localmente

Requisitos: Java 25 e Docker (para os testes).

```bash
./gradlew test        # testes unitários e de integração (PostgreSQL em contêiner)
./gradlew bootRun     # executa a API em http://localhost:8080
```

Para executar, a API precisa de um PostgreSQL com os bancos `iptu` e `creche`, de um provedor OpenID Connect, de um armazenamento S3 e de um servidor SMTP. Os endereços padrão estão em `src/main/resources/application.yml` e podem ser trocados por variáveis de ambiente:

| Variável | Padrão |
| --- | --- |
| `APP_BANCOS_IPTU_URL`, `APP_BANCOS_IPTU_USUARIO`, `APP_BANCOS_IPTU_SENHA` | `jdbc:postgresql://localhost:5432/iptu`, `postgres`, `postgres` |
| `APP_BANCOS_CRECHE_URL`, `APP_BANCOS_CRECHE_USUARIO`, `APP_BANCOS_CRECHE_SENHA` | `jdbc:postgresql://localhost:5432/creche`, `postgres`, `postgres` |
| `JWT_ISSUER_URI`, `JWT_AUDIENCE` | `http://localhost:8180/realms/prefeitura`, `arquiteturagov` |
| `S3_ENDPOINT`, `S3_BUCKET`, `S3_CHAVE_ACESSO`, `S3_CHAVE_SECRETA` | `http://localhost:9000`, `documentos`, `minioadmin`, `minioadmin` |
| `SMTP_HOST`, `SMTP_PORT` | `localhost`, `1025` |
| `IPTU_EMISSOR_MODO`, `IPTU_EMISSOR_URL` | `SIMULADO`, vazio |
| `CORS_ORIGENS` | `http://localhost:4200` |

Com o perfil `producao` (`SPRING_PROFILES_ACTIVE=producao`), a aplicação se recusa a subir com o emissor de guias simulado.

Documentação da API: `http://localhost:8080/swagger-ui.html`. Saúde: `/actuator/health/liveness` e `/actuator/health/readiness`. Métricas: `/actuator/prometheus`.

## Imagem de contêiner

```bash
docker build -t arquiteturagov .
```

Atrás de proxy, informe também o proxy ao Gradle:

```bash
docker build \
  --build-arg GRADLE_OPTS="-Dhttps.proxyHost=PROXY -Dhttps.proxyPort=3128 -Dhttp.proxyHost=PROXY -Dhttp.proxyPort=3128" \
  -t arquiteturagov .
```

A imagem roda com usuário sem privilégios, recebe a configuração por variáveis de ambiente e não guarda estado, então pode ser executada com várias réplicas.

## Como acrescentar um módulo

1. Crie `modulos/<nome>/configuracao/<Nome>Banco` (constantes) e `<Nome>BancoConfig`, seguindo `CrecheBancoConfig`, com propriedades em `app.bancos.<nome>`.
2. Crie `db/<nome>/changelog-mestre.yaml` incluindo `db/plataforma/001-infraestrutura-modulo.yaml`.
3. Anote os serviços com `@Transactional(<Nome>Banco.TRANSACOES)`.
4. Para tarefas assíncronas, implemente `ProcessadorTarefa` com `@Qualifier(<Nome>Banco.MODULO)`.
5. Use o prefixo `/api/v1/<nome>` e, para rotas sem login, `/api/v1/public/<nome>`.

## Desenvolvimento com IA

As regras do projeto para agentes de IA (convenções obrigatórias, armadilhas conhecidas e critério de pronto) estão em [AGENTS.md](AGENTS.md), lido automaticamente por ferramentas como Codex, Copilot e Cursor. O [CLAUDE.md](CLAUDE.md) apenas importa esse arquivo, para que o Claude Code siga as mesmas regras. Ao mudar uma convenção, atualize o `AGENTS.md`.

## Licença

Distribuído sob a licença MIT. Veja [LICENSE](LICENSE).
