# Despolar v7 — IA contextual e monitoramento de conteúdo em janelas de 4 h

## Finalidade

O usuário pode avaliar textos de posts, capturas de Stories, imagens e descrições **fornecidos legitimamente**. A IA pontua **somente o discurso observado**, em escala experimental de 0 a 100. Não atribui filiação partidária, orientação política ou caráter ao criador. Não chama alegações de fake news automaticamente. Toda decisão de deixar de seguir permanece independente, com autorização do usuário.

## Componentes hexagonais

- Moderation Engine: `AiContentPort` (porta de saída) + `OpenAiContentAdapter` (adaptador externo) ou `DisabledAiAdapter` (offline) + `AnalyzePublicationService` (caso de uso). A heurística local permanece em `RuleEngine`.
- Backend: `MonitorUseCase` + `MonitorService` (caso de uso), `MonitorRepositoryPort` + `JdbcMonitorAdapter` (persistência), `FourHourMonitorScheduler` (adaptador de entrada) e `MonitoringController` (API REST).
- Frontend: `MonitoringPanel.tsx`, botão de execução, lista dos ciclos, entrada autorizada de evidência e histórico por perfil.

## Provedor de IA e privacidade

Padrão `AI_ENABLED=false` (funciona apenas com heurística). Para ativar IA, configure `AI_ENABLED=true`, `OPENAI_API_KEY`, e, se necessário, `OPENAI_MODEL` no `.env` local. `OPENAI_API_KEY` nunca deve ser incluída no código nem enviada ao frontend.

A engine envia descrição, OCR e até uma imagem por requisição externa via HTTPS ao serviço escolhido. Usa `store:false` na solicitação à OpenAI, mas isso **não significa retenção zero ou ausência de processamento pelo provedor**. Consulte contrato, política de dados e a jurisdição aplicável antes de enviar conteúdo pessoal. Sem a chave, o usuário tem o modo local.

A análise de vídeo permanece limitada a quadros via OCR; o áudio e a semântica visual dos quadros continuam sem cobertura, mesmo quando a IA estiver ativa para texto e imagem. A decisão será REVIEW nos casos incompletos.

As respostas da IA são validadas com JSON Schema estruturado. O resultado `factualClaims` apenas identifica alegações que deveriam passar por verificação humana e por fontes independentes. A detecção de fake news **não está automatizada**.

## Monitoramento 4h

Cron padrão: `0 0 */4 * * *` em UTC. Cada ciclo às 00, 04, 08, 12, 16 e 20 horas UTC analisa evidências presentes na **janela fechada anterior**. O cadastro da conta e os perfis devem existir na importação ativa. O monitoramento precisa ser habilitado no painel; ele não busca automaticamente Stories ou posts de contas de terceiros.

O endpoint `/api/accounts/{id}/monitor/evidence` recebe `{username,type:"POST"|"STORY",texts:[...]}`; aplica heurística local ou, com `AI_ENABLED=true`, chama a Analysis Engine para avaliação semântica e fallback local em falhas; guarda métricas e um HMAC-SHA256 dos textos com a chave local `MONITOR_FINGERPRINT_SECRET`. Não salva os textos nem as imagens.

A janela no banco tem chave única `(account_id,bucket_at)` para evitar ciclos duplicados. Se não houver acesso autorizado a evidências, o status será `NO_AUTHORIZED_SOURCE` (sem pontuação). `LOW_SAMPLE` significa menos de três evidências na janela. Se apenas dados antigos existirem, o status será `NO_NEW_EVIDENCE` (também sem pontuação). Tendência só é calculada com três ou mais novas amostras, comparadas a um ciclo anterior com cobertura suficiente.

A flag de alegações falsas verificadas conta apenas registros prévios de checagem humana (`fact_checks` com `FALSE_VERIFIED`). O monitor não considera qualquer avaliação de IA prova de falsidade.

## Iniciar e validar

1. Faça backup dos volumes e da configuração antes de atualizar.
2. Defina variáveis em `.env`, incluindo `MONITOR_FINGERPRINT_SECRET`, gerado por exemplo no PowerShell com: `[Convert]::ToHexString([System.Security.Cryptography.RandomNumberGenerator]::GetBytes(32))`.
3. Execute `docker compose up --build -d`. Acesse `http://localhost:3000`.
4. Importe ZIP, acesse **Acompanhamento 4h**, ative e envie textos autorizados.
5. No menu **Pré-publicação**, envie a imagem do teste e sua descrição; com `AI_ENABLED=true`, aparecerá o parecer da IA com confiança, sinais e alegações factuais a verificar.
6. `docker compose logs -f api analysis-engine`. Logs não contêm payloads por decisão de implementação. Verifique logs e dados do painel após o primeiro ciclo.

## Limitações e validação

A função não é uma coleta de terceiros em tempo real. A API oficial do Instagram não fornece acesso irrestrito a publicações/Stories de todas as contas importadas. Exige conectores autorizados, dados enviados pelos usuários ou fontes elegíveis. Não se deve obter conteúdo privado ou burlar restrições.

Antes de produção: autenticação e isolamento de tenants, consentimento, proteção contra abuso, gestão de segredos, testes com PostgreSQL+Kafka integrados, migrações Flyway, auditoria de decisões, métricas de erro por categoria e avaliações com amostras anotadas para medir falsos positivos.
