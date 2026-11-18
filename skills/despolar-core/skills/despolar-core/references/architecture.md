# Arquitetura proposta — Despolar v2

## Linguagem e componentes
- Frontend React + TypeScript; dashboards com React Query, rotas, design system acessível; permissões e exportação.
- Backend Java 21 + Spring Boot; arquitetura hexagonal, PostgreSQL, OpenAPI e autenticação OAuth/OIDC.
- Kafka para `PostDiscovered`, `ClaimExtracted`, `ClaimVerified`, `EvidenceReviewRequested`, `ProfileRiskRecomputed`, `RiskAlertRaised`, `RiskAlertRetracted`, `DashboardProjectionUpdated`, `UserActionRequested`.
- Workers Python/Java isolados para OCR/ASR, coleta consentida, evidências, orquestração dos agentes, processamento de áudio/vídeo.
- Circuit breakers Resilience4j, timeouts, retries idempotentes, DLQ e rastreamento OpenTelemetry/Grafana.
- **Eventos Kafka por IDs de recursos e metadados mínimos**; texto bruto não trafega desnecessariamente em tópicos ou logs. Casos que necessitam mídia usam storage controlado, expiração, criptografia e URLs temporárias autorizadas.

## Contextos de domínio
`Identity & Consent` -> `Social Connection` -> `Content Ingestion` -> `Claim Registry` -> `Evidence & Verification` -> `Profile Risk` -> `Polarization Insights` -> `Dashboard Read Model` -> `Actions & Review` -> `Audit & Data Rights`.

## Endpoints propostos (não implementados)
- `POST /api/v1/connections` — iniciar conexão de uma rede, com OAuth/permissões quando suportado.
- `POST /api/v1/imports` — conteúdo ou exportação fornecido voluntariamente.
- `GET /api/v1/dashboard/overview?period=30d` — métricas agregadas e cobertura.
- `GET /api/v1/followed-profiles` — perfis visíveis e amostras verificadas.
- `GET /api/v1/followed-profiles/{profileId}/assessments` — verificação e evidências.
- `POST /api/v1/claims/{claimId}/recheck` — refazer conclusão.
- `POST /api/v1/assessments/{assessmentId}/appeals` — contestar com evidência.
- `GET /api/v1/depolarization/insights` — exposição a conteúdos polarizadores e diversidade de fontes.
- `POST /api/v1/actions` — **solicitação**, nunca efetivação automática sem consentimento.
- `GET /api/v1/audit-events` — auditoria.
- `DELETE /api/v1/me/data` — solicita exclusão.

## Dados essenciais
`social_connection`, `followed_profile`, `content_item`, `claim`, `evidence_source`, `claim_verdict`, `post_assessment`, `profile_risk_snapshot`, `polarization_insight`, `user_recommendation`, `user_action`, `consent_record`, `audit_event`, `analysis_job`.

Separar dados de *alegação factual* e *linguagem polarizadora*. Materialidade e decisão de refutação devem ser campos explícitos e versionados. Índices por tenant/profile/post/window. Ledger de rechecagem e revogação.

## Integração real com plataformas
As APIs oficiais da Meta concentram-se na gestão de contas profissionais e não fornecem acesso geral e irrestrito ao feed de todos os perfis pessoais seguidos. **Não prometer monitoramento automático universal do Instagram**. MVP pode usar conteúdo publicamente acessível através de meios autorizados, exportações legítimas fornecidas pelo usuário e URLs/conteúdos compartilhados manualmente; avaliar plataforma por plataforma. Não orientar scraping não autorizado, reutilização de sessão para burlar limites nem contorno de bloqueios. Stories privados podem ser inacessíveis.

## Segurança e qualidade
LGPD, consentimento explícito, escopo, minimização, direito de exclusão, medidas contra abuso, controle de acesso por tenant; teste com rótulos humanos diversos para falso positivo, falso negativo, concordância interavaliador e eventual viés político. Verificar se uma fonte muda uma conclusão histórica. Evitar publicação de listas acusatórias e automação de unfollow sem confirmação.

## Módulos complementares preservados
Ferramentas antigas de unfollow de não seguidores, fila pendente/em revisão, métricas por perfil, stories, pré-publicação criativa, criador de Reels e relatórios devem aparecer como **módulos secundários**, sem alterar a missão principal de despolarização.
