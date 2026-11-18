# Mapa dos dashboards — backlog de UI

| Painel | KPIs | Filtros | Ação | Critério de aceitação |
|---|---|---|---|---|
| Saúde informacional | perfis, posts acessíveis, factuais verificados, falsos comprovados, % cobertura, alertas >10% | rede, 7/30/90 dias, status | abrir perfil/alegações | cada KPI tem denominador, período e cobertura |
| Perfis seguidos | taxa falsa, n, c, evolução, última revisão | pesquisa, risco, amostra, origem | revisão, silenciar/unfollow voluntários | taxa exata; nunca classificar automaticamente com amostra insuficiente |
| Auditoria | claims com ID, post, veredito, fontes, datas, agente, revisão | veredito, período, origem | contestar/rechecar | clickthrough permite reconstituir evidência |
| Polarização | hostilidade discursiva, repetição de origem, diversidade de leitura | rede, período e tipo de mídia | diversificar conteúdos | não pontuar visão política; separar de desinformação |
| Plano de ação | recomendações, revisões pendentes, tendência pós-ação | ação, data, prioridade | aplicar com consentimento | não chamar API sem aprovação explícita |
| Transparência | cobertura API, falhas, modelos/versões, limitações | origem, job, agente | exportar/apagar/revogar | sem dados sensíveis no log; indicador “sem acesso” claro |

**Comparabilidade**: sempre manter janela, cobertura e definições constantes ao comparar períodos, apontando quando não for possível. Gráfico de falsidade sem fonte/denominador = erro de produto.

## Wireframe de visualização
```
DESPOLAR  [rede] [30 dias] [status de coleta]
[Contas seguidas] [Posts acessíveis] [Checados] [Cobertura]
[Alertas > 10%] [Taxa da amostra] [Casos inconclusivos]

Evolução da exposição       Perfis que exigem revisão
[linha por período]         [taxa, N, cobertura, status]

Alegações e evidências      Ações para despolarizar
[cartões com fontes]        [diversificar | silenciar | revisar]

Auditoria e consentimentos  [modelos] [fontes] [revisões] [exportar]
```
