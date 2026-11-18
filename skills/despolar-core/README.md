# Despolar Core v2 — projeto central de despolarização

Pacote original de Agent Skills do Claude + contrato, arquitetura e dashboard demonstrativo. **Não** é scraper nem aplicativo de monitoramento funcional de redes sociais; há amostras fictícias para teste offline.

## Instalar no Claude
Importe **somente** `despolar-core.zip` inicialmente, em `Customize > Skills > Create skill > Upload a skill`, usando a opção de upload da sua conta. O ZIP tem um único diretório raiz com `SKILL.md` em seu interior. Se quiser criar uma orquestração de múltiplos agentes, os módulos individuais estão em `modules/*.zip`.

## Arquivos principais
- `despolar-core.zip` — skill principal.
- `modules/*.zip` — sete skills especialistas.
- `DESPOLAR_PRD_V2.md` — visão, requisitos, dashboards, backlog e contrato conceitual.
- `dashboard_demo.html` — protótipo offline com dados sintéticos, filtros, detalhes, alertas e troca do limite.
- `scripts/score_profiles.py` e `data/demo_profiles.csv` — pontuação determinística para testes, **sem verificação factual automática**.
- `TESTES_CLAUDE_V2.md` — prompts e cenários de validação.

## Importante
Rótulos são internos e dependem de evidências e amostras suficientes. O limiar padrão é **maior que 10%**, jamais igual a 10%. Falta de evidência não prova falsidade. Nenhuma integração externa é incluída.
