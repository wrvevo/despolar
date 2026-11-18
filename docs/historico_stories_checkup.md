# Despolar v4 — Histórico, Stories e Check-up de Desinformação

## Escopo

### Histórico do termômetro de polarização (v0.2)

- O botão **Reanalisar e registrar histórico** adiciona um registro temporal, mantendo a última pontuação em `content_assessments`.
- O botão **Ver histórico** mostra avaliações anteriores (até 100 no painel), tendência entre as duas mais recentes e um gráfico temporal.
- Mesma amostra de textos => `SAME_SAMPLE`, logo uma nova execução não representa aumento/redução real da polarização. Hash SHA-256 da amostra normalizada (não salva texto bruto).
- Os dados dos Stories são separados dos posts (`post_count`, `story_count`, pontuações individuais); o índice geral segue a mesma heurística dos textos anteriores, por compatibilidade.
- Uma nova avaliação invalida aprovações anteriores para filas. A comparação só é interpretável quando a amostragem e o período são semelhantes. Não há perfilamento de crenças políticas individuais.

### Stories

- A primeira versão não captura Stories pelo Instagram automaticamente. O ZIP de seguidores não contém os Stories de perfis seguidos.
- É possível **enviar capturas PNG/JPEG** obtidas legitimamente, com limite de 8 MB. O backend usa OCR local via Tesseract (idiomas `por+eng`).
- O OCR apenas extrai texto. Verifique erros de reconhecimento e corrija o texto antes de clicar em **Reanalisar**; nuances visuais, música, áudio, memes e ironia não são interpretados.
- A imagem é processada em arquivo temporário removido no `finally`; o texto bruto enviado para análise não é persistido. Não envie conteúdo privado sem autorização.

### Checagem factual: primeira etapa manual

- A função `Check-up de desinformação` é uma estrutura de **registro manual**, não um verificador automático de fatos.
- Cada registro contém o perfil, a **afirmação factual específica**, origem (post/story/outro), links do conteúdo e da evidência, veredicto, notas e data.
- Estados: `UNVERIFIED`, `DISPUTED`, `FALSE_VERIFIED`, `TRUE_VERIFIED`, `CORRECTED`.
- Para `FALSE_VERIFIED`, uma fonte HTTPS é obrigatória. O aplicativo **não valida a confiabilidade do conteúdo dessa URL**: exige-se revisão crítica humana.
- A flag é uma indicação de que **existe uma checagem manual de conteúdo**. NÃO caracteriza a pessoa como mentirosa, não presume intenção e não determina remoção.
- O botão de correção/reabertura modifica o estado, com registro no `fact_check_audit`. Se o registro de falsidade for corrigido, a flag deixa de aparecer na lista.
- Não se atribui nota numérica de desinformação enquanto não houver fonte, método validado e possibilidade de correção transparente.
- Referência para desenho de procedimentos: [IFCN Code of Principles](https://ifcncodeofprinciples.poynter.org/the-commitments).

## Endpoints

```text
GET  /api/accounts/{id}/polarization/{username}/history?limit=100
POST /api/accounts/{id}/polarization/analyze-mixed     {username, posts:[], stories:[]}
POST /api/accounts/{id}/polarization/story/ocr         multipart file (PNG/JPEG)
GET  /api/accounts/{id}/fact-checks/flagged
GET  /api/accounts/{id}/fact-checks/{username}
POST /api/accounts/{id}/fact-checks/{username}         {claim,type,verdict,evidenceUrl,contentUrl,note}
PATCH /api/accounts/{id}/fact-checks/{checkId}        {verdict,evidenceUrl?,note?}
GET  /api/accounts/{id}/fact-checks/audit/{checkId}
```

## Como atualizar v3 → v4 (Windows e Docker)

1. Faça backup do banco antes de atualizar, preferencialmente com `docker compose exec -T postgres pg_dump -U despolar -d despolar > backup_despolar.sql` via PowerShell/CMD.
2. Extraia o código v4 na pasta atual preservando `.env` e o volume `despolar_db`.
3. Execute `docker compose up --build -d`.
4. Abra `http://127.0.0.1:3000` e acesse **Termômetro de conteúdo**.
5. Faça uma nova análise usando textos de postagens e/ou Stories e teste **Ver histórico**. Uma medição v3 anterior é migrada como o primeiro ponto (quando existir).
6. Escolha um perfil em **Checagens**, registre uma alegação como **Em verificação** e, se houver fontes suficientes, atualize o veredicto com base em evidências verificáveis.

**Não execute `docker compose down -v`**; isso remove o volume PostgreSQL e todos os históricos.

## Limitações de validação

- A sintaxe TSX e scripts JavaScript podem ser verificados sem instalar as dependências; a compilação Maven/React completa e a execução PostgreSQL/Docker devem ser validadas no Windows.
- O OCR depende do pacote Tesseract incluído na imagem do backend (a construção da imagem requer download inicial dos pacotes).
- Não há captura automática de conteúdo de contas privadas, nem API oficial de Stories no Instagram integradas neste MVP.
- A marcação de falsidade é um registro feito pelo operador; a aplicação não atesta a veracidade de fontes automaticamente.
