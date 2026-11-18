# Verificação e revisão por múltiplos agentes

1. **IngestionAgent**: metadados de rede, tipo, consentimento, token de acesso tratado em vault, status da cobertura. Não coletar sem acesso legítimo.
2. **ClaimExtractionAgent**: OCR/ASR autorizado quando necessário; extrai afirmações, contexto e referências sem emitir veredito.
3. **EvidenceRetrievalAgent**: fontes primárias, registros públicos, versões históricas, fontes independentes, URL e data; sem acesso à web retorna insuficiente.
4. **FactCheckingAgent**: analisa evidências e enuncia veredito por alegação, com status separado para conteúdo enganoso por contexto.
5. **AdversarialReviewerAgent**: procura contra-evidências, erros de data/idioma/atribuição e tenta refutar a própria conclusão; discordâncias elevam prioridade humana.
6. **AccountRiskAgent**: agrega *posts*, nunca identidade política, e aplica regra de 10% de forma determinística.
7. **DepolarizationAgent**: estima padrões de hostilidade discursiva e concentração de fontes, não crenças privadas; sugere exposição diversa e ações reversíveis.
8. **AuditAgent**: registra proveniência, versões, lacunas, motivo, consentimentos e correções.

## Estado de evidência
- Fonte confiável não é sinônimo de fonte concordante; exigir pertinência temporal e independência.
- `REFUTED` exige evidência positiva de falsidade (ex. documento primário contraditório e checagem de contexto); “não achei na internet” => `INSUFFICIENT_EVIDENCE`.
- Alegações temporais devem ser verificadas na data em que foram feitas.
- Permitir contraposição da conta/usuário, contestação e correção, e reprocessar escores.
