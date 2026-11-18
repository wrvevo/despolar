package br.com.despolar.worker.application;
import com.fasterxml.jackson.databind.JsonNode;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Service;
import java.util.Set;
@Service
public class AnalysisMetricsService implements AnalysisEventUseCase {
  private static final Set<String> DECISIONS=Set.of("ALLOW","REVIEW");
  private final MeterRegistry metrics;
  public AnalysisMetricsService(MeterRegistry metrics){this.metrics=metrics;}
  @Override public void process(JsonNode event) {
    // Only aggregate metadata. Never add analysisId to metric tags.
    if(!"1".equals(event.path("schemaVersion").asText()) || event.path("analysisId").asText().isBlank())
      throw new IllegalArgumentException("Evento de analise sem schemaVersion ou analysisId valido");
    for(String restricted: new String[]{"description","extractedText","image","video","username","email","rawPayload"})
      if(event.has(restricted))throw new IllegalArgumentException("Campo proibido no evento: "+restricted);
    String decision=event.path("decision").asText();
    if(!DECISIONS.contains(decision))throw new IllegalArgumentException("Decisao desconhecida");
    int score=event.path("polarizationScore").asInt(-1);
    if(score<0||score>100)throw new IllegalArgumentException("Indice fora do intervalo");
    metrics.counter("despolar.worker.events.total","decision",decision).increment();
    metrics.summary("despolar.worker.polarization.score","decision",decision).record(score);
  }
}
