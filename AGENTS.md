# AGENTS.md

Guia compartilhado para agentes de desenvolvimento (Cursor Cloud Agents e Codex) e para pessoas. Ambos os agentes leem este arquivo; mantenha-o atualizado.

## Projeto

**despolar** — Despolar: IA contextual para analisar publicações em redes sociais, sinais de polarização e desinformação, e gerenciar seguidores (multi-módulo: backend, analysis-worker, moderation-engine, frontend, agent; Java 21, Spring Boot 3.5, Kafka, PostgreSQL, observabilidade).

### Stack e estrutura

- `backend/` (Java 21, Spring Boot 3.5.x, Maven)
- `analysis-worker/` e `moderation-engine/` (Java 21, Spring Boot 3.5.x, Maven)
- `frontend/` (painel web) e `agent/` (agente local Node.js em `agent.mjs`)
- Infra: `compose.yaml` (PostgreSQL, Kafka KRaft, backend, engine, worker, painel); perfil `observability` (Grafana, Prometheus, Tempo)
- Documentação de arquitetura em `docs/` e skills do domínio em `skills/despolar-core/`

### Comandos

```bash
cd backend && mvn -B verify
cd analysis-worker && mvn -B verify
cd moderation-engine && mvn -B verify
cp .env.example .env  # ajuste as senhas antes de subir
docker compose up --build -d
```

IntelliJ: Abra a pasta raiz no IntelliJ e importe `backend`, `analysis-worker` e `moderation-engine` como módulos Maven (JDK 21).

## Regras do projeto

- Leia `docs/arquitetura.md`, `docs/arquitetura_hexagonal_kafka.md` e `docs/regras_protecao.md` antes de alterar fluxos de análise ou moderação.
- Nunca commite `.env`, tokens da Meta/Instagram ou dados pessoais reais; use `samples/` apenas com dados fictícios.
- Preserve o volume `despolar_db` e o nome de projeto Compose `despolar-local` em upgrades.
- A engine de pré-publicação permanece em modo simulação/parecer preliminar; não altere esse comportamento sem registrar a decisão em `docs/EVOLUCAO.md`.

## Fluxo de trabalho dos agentes

Cursor e Codex trabalham em conjunto, sem se atropelar:

1. **Nunca commitar direto na `main`.** Todo trabalho acontece em branch própria e entra por Pull Request.
2. **Branches por agente:**
   - Cursor: `cursor/<descricao-curta>-<sufixo>`
   - Codex: `codex/<descricao-curta>`
   - Use letras minúsculas e hífens.
3. **Commits automáticos e pequenos:** um commit por etapa lógica já validada (build/testes locais passando), usando Conventional Commits em português, por exemplo `feat: adiciona validação de lote` ou `fix: corrige cálculo de estoque`.
4. **Pull Request:** abra um PR por branch usando o template em `.github/pull_request_template.md`. O CI (quando existir) deve passar antes do merge. O merge é feito por uma pessoa.
5. **Antes de começar:** `git fetch origin`, leia o PR e a branch abertos pelo outro agente e o histórico em `docs/EVOLUCAO.md`. Se houver trabalho sobreposto, rebaseie sobre a `main` ou combine a divisão no PR.
6. **Registro de evolução:** ao concluir uma entrega, acrescente uma entrada em `docs/EVOLUCAO.md` (data, agente, resumo, PR). Isso garante que o próximo agente entenda o que mudou e por quê.
7. **Segredos:** nunca commite credenciais, tokens, `.env` ou dados reais. Se encontrar algum, avise no PR e não replique o valor.
8. **Mudanças arriscadas** (migrações de banco, contratos públicos, infraestrutura, segurança) devem ser descritas no PR e exigem revisão humana.

## Definição de pronto

- Compila e os testes existentes passam.
- Código novo relevante tem teste.
- Documentação e `docs/EVOLUCAO.md` atualizados.
- PR descreve o que mudou, como testar e riscos.
