# Despolar v5 — Motor de análise pré-publicação

## Objetivo

Um **serviço independente de plataformas** capaz de receber descrição, imagem e vídeo e produzir uma **recomendação preliminar e explicável** antes de qualquer rede social decidir publicar ou disponibilizar conteúdo. O backend do Instagram e seu PostgreSQL não dependem da engine. A nova rede social poderá invocar esta API diretamente via uma camada de publicação futura.

**A engine não publica, remove, oculta nem armazena conteúdo.** O serviço avalia e retorna um parecer; a futura rede social deverá implementar autenticação, fila de revisão humana, direito a recurso e política de publicação própria.

## Diagrama

```mermaid
flowchart LR
    U[Autor envia post] --> G[API de publicação futura]
    G --> E[Despolar Analysis Engine v1]
    E --> OCR[OCR / imagens e quadros de vídeo]
    E --> R[Regras explicáveis / polarização e risco]
    OCR --> R
    R --> V{Parecer}
    V -->|ALLOW preliminar| G
    V -->|REVIEW| H[Revisão humana / recurso]
    H --> G
    G --> P[Publicação na rede social]
```

O caminho de publicação é **proposto**, não implementado nesta versão. Não existe endpoint de publicação nem aprovação automática por terceiros no MVP.

## Endpoints

- `GET /engine/v1/health` — disponibilidade.
- `GET /engine/v1/policy` — cobertura, limitações e versão de política.
- `POST /engine/v1/analyze` — `multipart/form-data` com campos opcionais `description`, `image`, `video`. Pelo menos um obrigatório.

Exemplo de uso na máquina local (PowerShell):

```powershell
curl.exe -sS http://127.0.0.1:3000/engine/v1/health
curl.exe -sS -X POST http://127.0.0.1:3000/engine/v1/analyze -F "description=Vamos debater o orçamento com respeito"
curl.exe -sS -X POST http://127.0.0.1:3000/engine/v1/analyze -F "description=Legenda para vídeo" -F "video=@C:\Users\voce\Videos\amostra.mp4"
```

Exemplo de resposta para texto:

```json
{
  "analysisId": "uuid-gerado-por-requisicao",
  "evaluatedAt": "2026-10-30T00:00:00Z",
  "decision": "ALLOW",
  "polarizationScore": 0,
  "policyRiskScore": 0,
  "signals": [],
  "unassessed": [],
  "reasons": ["Nenhum padrão das regras textuais foi detectado; não representa garantia de conteúdo seguro ou verdadeiro.", "A engine não verifica a veracidade de afirmações nem infere a ideologia do autor."],
  "media": {"imageType": null, "videoType": null, "framesInspected": 0, "videoDurationSeconds": 0, "videoHasAudio": false, "imageOcrSucceeded": true, "videoFramesOcrSucceeded": true},
  "policyVersion": "despolar-heuristics-0.5.0",
  "contentStored": false,
  "humanReviewRequired": false
}
```

**Estados atuais:**

| Estado | Significado | Decisão de publicação futura |
|---|---|---|
| `ALLOW` | Nenhum alerta nas regras textuais aplicadas e sem modalidades desconhecidas | Ainda sujeito a checagens complementares e política editorial |
| `REVIEW` | Sinais preocupantes ou cobertura incompleta | **Não liberar automaticamente**; enviar à revisão |
| Erro `4xx`/`5xx` | Conteúdo inválido, não processável ou erro de análise | **Falha fechada:** não liberar publicação |

`BLOCK` **não** é produzido por heurísticas de palavras isoladas. Bloqueios definitivos exigem política comprovada, checagem de contexto e mecanismo de recurso humano. Não existem rótulos de esquerda/direita nem perfilamento ideológico pessoal.

## Cobertura por formato

| Fonte | No MVP | Lacunas |
|---|---|---|
| Descrição | Normalização, retórica politicamente polarizada, indícios de ameaça explícita | Ironia, citações, tradução, ambiguidades, fact-checking |
| Imagem | Validação de assinatura; OCR com Tesseract em PT/EN | Significado visual, memes sem texto, deepfakes |
| Vídeo | `ffprobe` para duração/áudio; `ffmpeg` para até 4 quadros; OCR dos quadros | Transcrição do áudio, interpretação de vídeo contínuo, deepfakes |

Em qualquer envio de imagem ou vídeo, a engine emite `REVIEW` porque a análise multimodal semântica ainda não está implementada. **Enviar mídia não significa que ela foi plenamente moderada.**

## Desenho de não retenção

1. O `nginx` serve o painel e encaminha `/engine/` ao serviço. Desabilitamos o buffer de proxy de requisição nessa rota, e montamos `/var/cache/nginx` em `tmpfs` para cobrir temporários residuais.
2. `Spring Multipart` usa `/tmp/despolar-uploads`, que está em um **tmpfs** do container `analysis-engine` (RAM). Tamanho máximo da requisição: **64 MB**; imagem **8 MiB**; vídeo **48 MiB**, duração **até 60 s**.
3. A engine copia para diretório aleatório restrito em `/tmp`, valida assinaturas de PNG/JPEG/WEBP/MP4/WEBM, executa programas com **tempo limite**, extrai o mínimo de texto necessário e **exclui os temporários no `finally`**.
4. Não existe datasource, volume persistente, endpoint de consulta de análise ou tabela SQL para payloads. O texto extraído é descartado em memória ao final da requisição. Logs da engine não devem conter descrição, OCR ou nome do arquivo.
5. O painel exibe o resultado somente no estado do componente enquanto a página estiver aberta; o usuário recebe o parecer e pode guardá-lo fora da engine.

Não confundir **não persistir no serviço** com garantia absoluta de zero retenção em todas as camadas. Arquivos podem existir transitoriamente em RAM e serem acessíveis durante o processamento. O navegador e o cliente que originou o conteúdo conservam suas próprias cópias; a futura rede social definirá sua própria política de armazenamento. Dump de memória, logs de proxies externos, backups de VM e telemetria devem permanecer desabilitados ou receber revisão própria em produção.

## Segurança e restrições para produção

- Em desenvolvimento, a UI fica exposta **apenas em `127.0.0.1:3000`**. O container da engine não publica uma porta no host.
- Em produção: autenticação/autorização por usuário e aplicação, TLS, cotas por tenant, antimalware, rate-limit, limite de descompressão, varredura de anexos, revisão de supply chain dos codecs, hardening adicional e testes de fuzzing.
- Não usar `ALLOW` sozinho para publicar vídeos/imagens sem análise de cena/áudio, nem para declarar fatos verdadeiros.
- Não usar a pontuação para inferir convicções políticas de pessoas ou bloquear automaticamente opiniões legítimas. Pontuações são heurísticas sujeitas a falsos positivos.
- Instrumentar apenas indicadores agregados (duração, status, tipo de conteúdo) sem anexar o payload ou conteúdo derivado.

## Testes de fumaça

```powershell
docker compose up --build -d
docker compose ps
curl.exe http://127.0.0.1:3000/engine/v1/health
curl.exe -X POST http://127.0.0.1:3000/engine/v1/analyze -F "description=Defendo uma conversa respeitosa sobre eleições"
```

Para executar testes unitários com Maven no serviço:

```powershell
docker compose build analysis-engine
docker compose logs analysis-engine
```

Pode-se validar as regras isoladas com o JDK 21:

```bash
javac -d /tmp/despolar-test moderation-engine/src/main/java/br/com/despolar/engine/RuleEngine.java moderation-engine/smoke/RuleEngineSmoke.java
java -cp /tmp/despolar-test RuleEngineSmoke
```

## Backlog (ordem sugerida)

1. Adicionar motor semântico de imagem (modelo local) com revisão de direitos autorais, privacidade e vieses.
2. Transcrever áudio de vídeos localmente (por exemplo, `whisper.cpp`) sem persistir arquivos e validar ASR em português.
3. Checagem factual **com fonte e evidência**, distinguindo informação não verificada, falsa comprovada e contestada, com processo de apelação.
4. Integrar API em gateway de publicação de nova rede social, com filas de moderação humana e revisão/recursos.
5. Executar testes de carga, proteção contra mídia malformada e integração de ponta a ponta.
