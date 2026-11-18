# Despolar v6 — arquitetura hexagonal, Kafka e observabilidade

## Contextos e limites

- **backend** — API web de contas e operações. Camada `domain` contém as regras textuais; `application/port/in` e `application/port/out` definem a consulta do painel, que usa `adapter/out/persistence` (JDBC). Demais casos de uso v5 foram **encapsulados em `application/legacy`** para migração incremental. Não considere a API administrativa totalmente hexagonal até eliminar esse acoplamento legado ao `Store`.
- **moderation-engine** — núcleo hexagonal efetivo: `domain` (regras), `application` (orquestração), `application/port/in`, `application/port/out`, `adapter/in/web`, `adapter/out/media`, `adapter/out/kafka`.
- **analysis-worker** — `adapter/in/kafka` -> `application` -> Micrometer (processamento de metadados sem conteúdo).
- **frontend** — apresentação React/Vite mantida, APIs existentes preservadas.
- **agent** — agente local Chrome existente; não publicar este agente como endpoint de internet.

```mermaid
flowchart LR
   Web[Frontend / cliente futuro] --> GW[HTTPS Gateway + OIDC (futuro)]
   GW --> API[Despolar API]
   Web --> Engine[Analysis Engine HTTP /engine/v1/analyze]
   API --> DB[(PostgreSQL)]
   Engine --> OCR[OCR / FFmpeg tmpfs]
   Engine --> Rules[Dominio: Policy Rules]
   Engine -. evento SEM CONTEUDO .-> K[(Kafka)]
   K --> Worker[Analysis Worker]
   Worker --> Metrics[Prometheus]
   Engine --> Metrics
   API --> Metrics
   Metrics --> Grafana
   Engine -. traces .-> OTEL[OTel Collector]
   API -. traces .-> OTEL
   OTEL --> Tempo
```

## Fluxo real já implementado

1. O cliente envia descrição/imagem/vídeo ao endpoint síncrono `POST /engine/v1/analyze` (via nginx).
2. `AnalyzePublicationUseCase` usa `MediaInspectorPort`; adaptador OCR/FFmpeg lida com mídia temporária em `tmpfs`, com limpeza no `finally`.
3. `RuleEngine` avalia texto em memória, distinguindo assunto político de tom confrontativo; o resultado é preliminar e falível.
4. `AnalysisEventPort` publica `despolar.analysis.completed.v1` com apenas `schemaVersion, analysisId, evaluatedAt, decision, polarizationScore, policyRiskScore, policyVersion, unassessedCount, imagePresent, videoPresent, humanReviewRequired`.
5. `analysis-worker` consome esse evento e atualiza métricas de distribuição, sem guardar imagens/vídeos/descrições.
6. Falhas transitórias no consumer geram até 2 reentregas + encaminhamento à `.DLT`. A DLT também contém **somente metadados** e deve ser monitorada.

**Não há análise de mídia assíncrona via Kafka nesta etapa.** Consulte `kafka_midia_arquitetura.md` e `media-analysis-request.schema.json` para comparação de URL/byte[] e contrato futuro. Consulte `integracao_meta_instagram.md` para viabilidade da API oficial.  Publicar o conteúdo bruto em um tópico Kafka violaria o requisito de não armazená-lo: Kafka mantém mensagens em disco e réplicas durante o prazo de retenção. Quando necessário, introduzir serviço de upload efêmero criptografado com TTL curto, autorização por uso único e descarte comprovável, e transmitir pelo Kafka apenas ID opaco de trabalho. Avaliar ainda exigências legais, logs e backups.

## Garantias e limitações

- Comunicação atual é HTTP síncrono + Kafka assíncrono **best effort** para métricas. Se Kafka falhar, o parecer HTTP continua funcionando; pode faltar um evento downstream. Um padrão outbox (metadata-only) ou publicação confirmada será necessário se entrega garantida for requisito de negócio.
- Kafka tem entrega pelo menos uma vez: métricas do worker podem contar novamente após recuperação/reprocessamento. Para resultados exatos, adicionar armazenamento deduplicado por `analysisId` com chave única e prazo de retenção, sem conteúdo bruto.
- A engine **não** é verificador completo de notícias falsas, transcritor de áudio, detector de deepfake ou filtro de opinião política. Conteúdos não analisáveis devem seguir a revisão humana.
- API de gestão herdada usa `LocalWriteFilter` com `X-Despolar-Local`: **não é autenticação**, por isso Compose só vincula o painel ao endereço de loopback. **NÃO publique a stack diretamente na internet.**
- Postgres ainda utiliza schema.sql com init sempre e não tem histórico de migração Flyway. Fazer a migração antes de produção, com backup e testes.

## Configuração

Cada serviço Spring inclui `application.yml` (configuração geral, variáveis e endpoints de observabilidade) e `application-local.yml` (perfil local ativado com `SPRING_PROFILES_ACTIVE=local`).

Exemplos:
- `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD` (backend)
- `KAFKA_BOOTSTRAP_SERVERS` (engine, worker), `KAFKA_EVENTS_ENABLED`, `KAFKA_ANALYSIS_TOPIC`
- `TRACING_ENABLED`, `TRACING_SAMPLING`, `OTLP_TRACES_ENDPOINT`

Nenhuma senha deve ser commitada; use secrets em produção. Não confundir variáveis do `docker compose` com endpoints de rede dos contêineres.

## Tópicos e contrato

- `despolar.analysis.completed.v1` (3 partições e réplica 1 apenas no laboratório local)
- `despolar.analysis.completed.v1.DLT` (3 partições)

O contrato está versionado em `docs/analysis-completed-event.schema.json`; usar schema registry/compatibilidade, ACLs, autenticação TLS/SASL, retenção e quotas ao migrar para broker gerenciado.

## Observabilidade

- Actuator privado: `/actuator/health`, `/actuator/prometheus`, `/actuator/metrics`.
- Métricas: `despolar.analysis.total`, `despolar.analysis.duration`, `despolar.kafka.publish.total`, `despolar.worker.events.total`, `despolar.worker.polarization.score`.
- Prometheus coleta os três serviços; Grafana (`localhost:3001`) provisiona Prometheus e Tempo.
- Logs estruturados ECS; jamais registrar texto de post, payload HTTP, cookies, token ou mídia.
- Tracing Micrometer/OTLP com amostragem definida por ambiente. `TRACING_ENABLED=true` somente com coletor instalado; não incluir dados de conteúdo como atributos de span.
- Alertas de produção sugeridos: DLT > 0, Kafka consumer lag alto, taxa elevada de `error`, tempo p95 excedido, OCR falhando, engine saturada.

## Critérios para primeira publicação online

**Bloqueadores obrigatórios antes de abrir para usuários:**
1. Autenticação OIDC/OAuth2 e autorização por tenant (usuário deve acessar apenas seus dados), auditoria e rate limiting no ingress.
2. HTTPS, WAF, limites de upload, scanning e isolamento da execução de mídia; endurecer SSRF e consumo de CPU/memória.
3. Banco com Flyway, backup/restauração e testes de concorrência; substituir `LocalWriteFilter` por Spring Security.
4. Kafka gerenciado com ACL, TLS/SASL, quotas, retenção documentada, DLT monitorada e idempotência.
5. Conformidade LGPD e política de retenção/consentimento; reavaliar o requisito de "não armazenar" considerando logs, proxies, crash dumps e fornecedores de observabilidade.
6. Pipeline CI/CD, imagens verificadas e scan de vulnerabilidades. Spring Boot 3.5.16 atingiu o fim do suporte OSS; migrar para linha Spring Boot 4 suportada após teste de compatibilidade.
7. Decisões de moderação sujeitas a contestação e revisão humana, evitando discriminação de opiniões políticas legítimas.

### Deploy futuro
Usar Kubernetes ou serviço container gerenciado com API stateless, autoscaling separado para engine e workers (inclusive Kafka lag), Postgres gerenciado e Kafka gerenciado. Manter agente Chrome **somente no dispositivo do usuário**, nunca como acesso remoto ao perfil pessoal via infraestrutura central.
