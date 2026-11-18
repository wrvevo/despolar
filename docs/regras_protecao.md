# Critérios de aceite — proteção de conta (Despolar v2)

1. Conta com status **MUTUAL**, **PROTECTED**, **FOLLOWER_ONLY** ou **UNAVAILABLE** não recebe autorização de clique.
2. Em **SIMULATE**, o agente não solicita permissão real nem grava tentativa de unfollow.
3. Em **LIVE**, cada clique em "Seguindo" exige `POST .../safety/permit`; o backend grava tentativa antes do clique.
4. Tentativas no intervalo de 15 minutos da última, ou acima das cotas horária/diária, são negadas; a operação é pausada antes de novo clique.
5. Após uma recusa explícita do Instagram, desafio ou confirmação incerta depois do clique, o item permanece em revisão e a conta entra em retenção manual.
6. Retenção não é liberada automaticamente após 30 minutos. O usuário deve verificar o Status da Conta e confirmar explicitamente.
7. Recomeçar o agente, usar outro agente ou reabrir o painel não reinicia contadores; ambos são mantidos no PostgreSQL.
8. Alterações de limites exigem não haver operação ativa e permanecem dentro dos intervalos conservadores impostos no backend.
9. A ausência de alertas no Despolar **não garante** que conteúdo esteja elegível para recomendação no Instagram.
10. O operador pode simular normalmente mesmo com retenção de segurança ativada.

## Smoke test manual no Docker

- Subir containers, importar `samples/exportacao_demo.zip`, abrir Proteção da conta e verificar 10/24h, 3/h, 15 min e janela 09–21.
- Ajustar limites pelo painel e conferir persistência após F5.
- Executar uma simulação de 3 itens: verifique `processed=3`, `removed=0` e nenhuma nova linha em `safety_attempts`.
- Em ambiente de testes isolado, usar chamadas autenticadas localmente para conferir `permit` e `hold`, sem deixar de seguir perfis reais. Verificar operações bloqueadas, linha de eventos e decisão de liberação.
