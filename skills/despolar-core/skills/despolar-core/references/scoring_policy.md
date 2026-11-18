# Política de pontuação, versão 2.0.0

**Base do produto**: janela padrão 30 dias; limiar padrão 10%; `false_rate > 10`, não `>= 10`. Contagem por post, não por afirmação. Post com três alegações refutadas = 1 post refutado. Post com 1 refutada e outras suportadas = 1 post refutado, exibindo contexto e materialidade.

## Definições
- `accessible_posts`: total de publicações legitimamente acessíveis na janela, considerando lacunas e APIs.
- `checked_factual_posts`: posts distintos com ao menos uma proposição factual e avaliação concluída; exclui aqueles em que todas as proposições centrais têm resultado inconclusivo.
- `verified_false_posts`: subconjunto do anterior com ao menos uma afirmação material `REFUTED` e fontes auditáveis.
- `coverage_rate`: `checked_factual_posts / accessible_posts * 100`. É proxy de cobertura e deve ser acompanhado de taxa de posts com alegações verificáveis; não equivale à porcentagem de *todos os posts da conta* que o app possui.
- `false_rate`: `verified_false_posts / checked_factual_posts * 100`; nunca compute se denominador for 0.
- `evidence_review_status`: `REVIEWED` ou `UNREVIEWED`.

## Alertas e limites
Alertas provisórios sempre exibidos se proporção observada >10%, com lacunas evidentes. Para alerta qualificado/privado “conta hostil à integridade informacional observada”: `checked_factual_posts >= 20`, `coverage_rate >= 60%`, revisão de provas e `false_rate >10%`. Inclua intervalo de incerteza e observe que tamanho de amostra não implica certeza estatística. Valores são **parâmetros de produto para teste**, não conclusão científica. Em produção, avaliar métricas de qualidade e efeito de denúncias erradas.

Se o usuário configura novo limite, persistir versão de política e recalcular históricos, com indicação de mudança de configuração.

## Interdições
- Não contar `MISLEADING_CONTEXT` como `REFUTED` no numerador por padrão.
- Não contar conteúdo sem evidência como verdadeiro, falso ou ofensivo.
- Não atribuir “hostil” ao caráter ou intenção de uma pessoa.
- Não bloquear/remover contatos automaticamente.
- Não usar orientação política como fator de pontuação.
