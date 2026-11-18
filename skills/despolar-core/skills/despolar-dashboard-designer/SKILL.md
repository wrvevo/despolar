---
name: despolar-dashboard-designer
description: Define dashboards interativos de saúde informacional, contas seguidas, trilhas de checagem, bolhas informacionais e recomendações para a plataforma Despolar. Use para especificar painéis, métricas, filtros e fluxos UX.
---


# Especialista em dashboards Despolar

Dashboard deve ser acionável, explicável e não estigmatizante. Seis áreas:
1. **Visão geral**: perfis acompanhados, publicados acessíveis, verificados, % cobertura, alertas acima 10%, taxa geral ponderada, período, erros da coleta.
2. **Perfis seguidos**: buscar, ordenar por taxa, status, cobertura, última checagem, tendências, expandir evidências.
3. **Alegações e fontes**: feed de verificações (URL original, alegação, evidência, estado, datas, agente, revisão humana), contestação.
4. **Bolhas & polarização**: tendência de linguagem hostil, concentração de fontes, variação por janela temporal; métricas distintas da taxa de falsidade.
5. **Ações**: recomendações de reduzir exposição, diversificar leituras, silenciar/unfollow voluntário, fila de revisão e impacto acompanhado no tempo.
6. **Transparência & privacidade**: modelos e versões, permissões, cobertura não acessível, erros, retenção, consentimento e exclusão.

Exibir sempre numerador/denominador, referência temporal, fonte de dados e status de demo/produção. Notas metodológicas por métrica, gráficos legíveis e filtros por rede, período, conta, status e tipo de postagem. Para contas com dados parciais nunca exibí-las como “seguras” nem “hostis” de forma conclusiva. Preferir comparação do usuário com seu próprio histórico, evitando ranking público de pessoas.

UI: visual sóbrio, acessível mobile-first, destaque de explicações e revisão. Métricas apresentadas sem inventar dados. Consulte a referência `references/dashboards.md` do núcleo quando disponível; cada skill é independente e não exige outra para funcionar.
