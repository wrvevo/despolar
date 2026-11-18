Veja [arquitetura_hexagonal_kafka.md](arquitetura_hexagonal_kafka.md) para a arquitetura atual v6.

# Arquitetura MVP — Despolar

## Decisão principal — navegador já autenticado

A API e o painel são containerizados. Um *agente local*, opcional, é executado no Windows porque os containers Docker não têm acesso direto e seguro à sessão Chrome do host. O agente inicia sessão CDP com o Chrome já aberto (Chrome 144+) em localhost:9222, identifica a única aba do usuário importado e não armazena senhas/cookies.

Fluxo:

```
Instagram exportado ZIP -> React -> POST /api/imports -> Spring Boot -> PostgreSQL
                                            |
                                  seguidores / seguindo
                                            |
                               fila PENDING / REVIEW
                                            |
                           operação SIMULATE ou LIVE
                                            |
Windows agent Playwright -> GET fila -> reutiliza aba Chrome -> reporta resultado -> PostgreSQL
                                            |
                                      painel (polling)
```

## Regras de negócio

- Perfil recíproco nunca entra na fila. Seguidor que você não segue também não entra.
- Status: `PENDING`, `REVIEW`, `REMOVED`, `PROTECTED`, `UNAVAILABLE`, `MUTUAL`, `FOLLOWER_ONLY`.
- `REVIEW` entra na fila apenas quando o operador seleciona `REVIEW` ou `BOTH`.
- Arquivo exportado é um snapshot, não um fluxo live.
- Importação posterior preserva decisões compatíveis enquanto o perfil continuar sem reciprocidade.
- A simulação NÃO altera os status dos perfis; registra `SIMULATED` somente nos itens da operação.
- Remoção real somente após retorno do navegador com botão `Seguir`.
- Se ocorre bloqueio explícito de atividade ou logout, pausa a operação. Sem tentativas de contornar limites.
- O painel pede confirmação explícita antes de criar operação real.

## Segurança / evolução

Para implantação pública/multiusuário, incluir autenticação forte do painel, segregação por tenant, armazenamento criptografado, rate limiting das APIs, suporte ao consentimento, CSP e isolamento completo do agente. O uso de depuração remota concede capacidades amplas sobre o Chrome conectado: o controle da aba no código não é um isolamento de segurança do navegador.

## Backlog

1. Testes de integração com Testcontainers (PostgreSQL) e testes Playwright de um Instagram mockado.
2. Migração do schema com Flyway, em vez de apenas SQL inicial.
3. Auditar os registros de remoção legados contra a sessão atual do Instagram, sem realizar novas ações.
4. Worker com retomada de transações após queda (leases/idempotência); neste MVP uma operação `RUNNING` interrompida por queda abrupta do agente requer tratamento administrativo.
5. Serviço de revisão de conteúdo: classificar **conteúdo postado** (político/não político, tópicos, intensidade de polarização), sem inferir filiação política pessoal. Explicar as evidências e permitir o usuário controlar filtros.
