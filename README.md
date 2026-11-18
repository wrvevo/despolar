# Despolar v7 — IA contextual e monitoramento a cada 4 horas

A nova versão adiciona um adaptador opcional de modelo multimodal e acompanhamento persistente de conteúdo autorizado. Leia [docs/ia_monitoramento_4h.md](docs/ia_monitoramento_4h.md) antes de ativar.

# Despolar v6 — hexagonal + Kafka + observabilidade

**Ambiente de laboratório local**, preparado para migração gradual à arquitetura online. Preserva importações ZIP, cruzamentos, painel de reciprocidade, termômetro, Stories, checagem manual e pré-publicação da v5.


## Integração Meta / mídia assíncrona — viabilidade

Veja [docs/integracao_meta_instagram.md](docs/integracao_meta_instagram.md): API oficial **não** permite listas nominais followers/following ou unfollow; funciona principalmente em contas profissionais com OAuth e escopos aprovados. A interface de login do Chrome **não** equivale à API oficial.

Veja [docs/kafka_midia_arquitetura.md](docs/kafka_midia_arquitetura.md) e [contrato proposto](docs/media-analysis-request.schema.json): Kafka **pode** transportar bytes ou referências a mídia; entretanto ambos podem implicar armazenamento temporário (no log Kafka ou objeto). A v6 **não** implementa o tópico de solicitação de mídia; publica apenas métricas de análise concluída.

## Executar no Docker Desktop

1. Instale Docker Desktop (WSL2 recomendado).
2. Faça backup do banco da v5. Em upgrade, **preserve o volume `despolar_db`** e use o mesmo nome do projeto Compose (`despolar-local`).
3. Copie `.env.example` para `.env`, altere `DB_PASSWORD`, `GRAFANA_PASSWORD`, `PGADMIN_PASSWORD`. Em upgrade, use **a senha anterior do PostgreSQL**, ou o container não autenticará.
4. No terminal desta pasta, execute:

```powershell
Copy-Item .env.example .env
# Edite .env antes de continuar!
docker compose up --build -d
docker compose ps
```

Abra **http://127.0.0.1:3000**. Por padrão sobe PostgreSQL, Kafka (KRaft), backend API, engine, worker e painel. A engine de pre-publicação permanece em **simulação/parecer preliminar**.

### Observabilidade opcional

```powershell
docker compose --profile observability up --build -d
```

Acesse **http://127.0.0.1:3001** com usuário `admin` e a senha `GRAFANA_PASSWORD`. Grafana provisiona Prometheus e Tempo. Para tracing, coloque `TRACING_ENABLED=true` no `.env` e recrie os serviços (`docker compose --profile observability up -d --force-recreate`).

### Verificar as mensagens Kafka sem conteúdo

```powershell
docker compose exec kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:9092 --list
docker compose exec kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server kafka:9092 --topic despolar.analysis.completed.v1 --from-beginning --max-messages 1
```

Abra o menu **Pré-publicação** do painel, envie uma descrição de teste e a primeira análise produzirá um evento com indicadores, sem texto/mídia. Para visualizar métricas, use Grafana ou a interface privada do Prometheus via docker networking. **Não copie logs completos dos usuários para suporte sem sanitização.**

### Build e testes

```powershell
docker compose build
# Testes Maven via ambiente de desenvolvimento, quando Maven estiver instalado:
cd moderation-engine; mvn test; cd ..
cd analysis-worker; mvn test; cd ..
```

Sem Docker disponível no ambiente de geração, o pacote foi validado estaticamente e com testes independentes de regras Java. **O build completo e a integração broker/worker precisam ser verificados no seu Docker.**

## Serviços

| Componente | Responsabilidade | Porta pública |
|---|---|---|
| `painel` | React/Nginx | 127.0.0.1:3000 |
| `api` | Importações, filas, histórico | Interna |
| `analysis-engine` | HTTP + regras + OCR + evento metadata-only | Interna |
| `analysis-worker` | Consumer Kafka, métricas | Interna |
| `kafka` | Broker local KRaft | Interna |
| `postgres` | Gestão do Despolar | Interna |
| `grafana` (opcional) | Métricas/traces | 127.0.0.1:3001 |

Leia **docs/arquitetura_hexagonal_kafka.md** antes de publicar. Esta versão **não tem autenticação multiusuário, Kafka TLS ou isolamento de tenants** e não deve ser exposta à internet em seu estado atual.
