# Transporte assíncrono de mídia pelo Kafka — decisão arquitetural

**Status:** desenho para evolução pós-v6, NÃO implementado nos workers do pacote atual. A v6 envia ao Kafka apenas `analysis.completed.v1`, com indicadores e sem conteúdo bruto. A API de análise pré-publicação é síncrona.

## Opções possíveis

| Mecanismo | Possível? | Efeito sobre privacidade | Recomendação |
|---|---|---|---|
| Kafka envia bytes da imagem/vídeo (`byte[]`) | Sim | **O payload será armazenado no log do Kafka**, possivelmente replicado, retido e incluído em backups e DLT | Somente conteúdo muito pequeno, se houver consentimento explícito e política de retenção curta; desabilitado por padrão |
| Kafka envia URL temporária assinada para objeto | Sim | O conteúdo é armazenado **temporariamente** em objeto (MinIO/S3); URL assinada é credencial de acesso | Recomendado para imagens/vídeos, se armazenamento efêmero for aceito |
| Kafka envia `mediaRef`/`jobId` opacos | Sim | Referência não é o conteúdo; lookup privado no worker | **Preferido**: IDs opacos e URL gerada pelo serviço autorizado de mídia, nunca incluir URL assinada no tópico |
| Somente HTTP em streaming | Sim | Sem armazenamento durável deliberado de mídia na engine; ainda há buffer temporário | **Preferido quando “não armazenar” for requisito absoluto**; não garante o fluxo assíncrono após o fim da conexão |

O limite padrão `message.max.bytes` do broker é aproximadamente 1 MiB por lote compactado. Não elevar indiscriminadamente os limites para carregar vídeos (impacto memória, latência, replicação e backpressure).

## Fluxo assíncrono recomendado (somente se aceitarmos armazenamento efêmero)

1. Cliente envia mídia via HTTPS ao serviço de ingestão. Valida tipo, limite, assinatura do arquivo, hash e consentimento.
2. Serviço grava objeto **criptografado**, em bucket privado, TTL e lifecycle curtos, sem versionamento, logs de corpo ou backups desse bucket.
3. Emite no Kafka `despolar.analysis.requested.v1`: `jobId`, `tenantId`, `mediaRef` opaco, tipo, SHA-256, tamanho, `expiresAt`, `traceId`, `schemaVersion`, `policyVersion`.
4. Worker autoriza acesso ao `mediaRef`, obtém URL assinada de curta validade por canal interno, faz download streaming, processa OCR/FFmpeg e apaga buffers temporários.
5. Publica `despolar.analysis.completed.v1` com resultado, sem texto nem bytes.
6. Elimina objeto imediatamente após processamento; job periódico remove órfãos e métricas monitoram objetos vencidos, Kafka lag, DLT.
7. Para evento expirado, marcar `EXPIRED/REVIEW`, não tentar leitura de objeto removido. DLT não guarda mídia ou URLs assinadas.

**Observação:** URLs pré-assinadas podem ser usadas mais de uma vez até expirar, dependendo do provedor; “uso único” requer controle adicional na própria aplicação ou gateway. Nunca deixar URLs públicas permanentes, e jamais aceitar URL arbitrária para download sem controle de SSRF e allowlist.

## Contrato proposto

Arquivo `media-analysis-request.schema.json`. Ele inclui `transport = OBJECT_REF | INLINE_BYTES` e regra de exclusividade, mas **não cria um consumidor nem o publisher de mídia na versão 6**. Quando usar `INLINE_BYTES`, serializar base64 acrescenta overhead; limitar a **64 KiB de conteúdo original** como teto experimental e exigir retenção curta. O armazenamento em Kafka continua existindo, ainda que por pouco tempo.

## Configuração futura

```yaml
# template NÃO ativado nesta entrega
# despolar:
#   media-jobs:
#     enabled: false
#     transport: OBJECT_REF  # INLINE_BYTES permitido somente com consentimento e tamanho baixo
#     inline-max-bytes: 65536
#     object-ttl-seconds: 900
#     request-topic: despolar.analysis.requested.v1
#     max-processing-retries: 2
```

Para **zero persistência deliberada de conteúdo** não habilitar `INLINE_BYTES` nem `OBJECT_REF`. A engine síncrona atual é o caminho; Kafka recebe exclusivamente metadados de conclusão. Também revisar proxy, temp files, tracing, ferramentas de OCR e logs antes de afirmar “zero retenção”.

Referências: https://kafka.apache.org/41/configuration/topic-configs/ ; https://docs.aws.amazon.com/AmazonS3/latest/userguide/using-presigned-url.html
