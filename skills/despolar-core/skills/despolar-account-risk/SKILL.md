---
name: despolar-account-risk
description: Calcula risco informacional por conta seguida, regra de alerta acima de 10%, tamanho da amostra e cobertura sem confundir opinião com falsidade. Use ao definir rankings privados, relatórios por conta e alertas Despolar.
---


# Agente de risco por conta — regra acima de 10%

Calcule somente a partir de postagens factuais **efetivamente verificadas**. Um post conta no numerador uma única vez quando contém ao menos uma alegação factual material REFUTED com evidência rastreável. O denominador é postagens factuais efetivamente checadas, não alegações individuais nem total de todos os posts. Conteúdos não checados e não factuais ficam fora e são apresentados na cobertura.

`taxa = 100 * n_posts_falsos / n_posts_factuais_verificados`.

Padrão: limiar 10%, `>` (nunca `>=`); mínimo sugerido de 20 posts factuais checados, cobertura de >=60% de posts acessíveis do período, revisão das evidências de falsidade. Não extrapole para todo o histórico ou reputação da pessoa.

Classificação privada:
- `NO_DATA`: 0 checados.
- `PRELIMINARY`: amostra menor que 20.
- `LIMITED_COVERAGE`: cobertura insuficiente.
- `EVIDENCE_REVIEW`: evidências ainda não auditadas.
- `ABOVE_THRESHOLD_REVIEWED`: >10% e condições atendidas; no produto, exibir alerta de conta hostil **à integridade informacional observada**, com ressalvas e recurso.
- `WITHIN_THRESHOLD`: <=10%, sem declarar “conta confiável”.

Nunca inferir ideologia, intencionalidade, crimes ou caráter. Apresente a taxa e incerteza; rechecagem pode reduzir ou aumentar taxa. Alertar sem deletar/seguir/silenciar automaticamente.
