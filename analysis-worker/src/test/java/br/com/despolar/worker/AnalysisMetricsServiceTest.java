package br.com.despolar.worker;
import br.com.despolar.worker.application.AnalysisMetricsService;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class AnalysisMetricsServiceTest {
 @Test void acceptsMetadataAndCounts() throws Exception {
  var registry=new SimpleMeterRegistry();var service=new AnalysisMetricsService(registry);
  var json=new ObjectMapper().readTree("{\"schemaVersion\":\"1\",\"analysisId\":\"id1\",\"decision\":\"REVIEW\",\"polarizationScore\":60}");
  service.process(json);
  assertEquals(1,registry.get("despolar.worker.events.total").tag("decision","REVIEW").counter().count());
 }
 @Test void forbidsRawContent() throws Exception {
  var service=new AnalysisMetricsService(new SimpleMeterRegistry());
  var json=new ObjectMapper().readTree("{\"schemaVersion\":\"1\",\"analysisId\":\"id1\",\"decision\":\"ALLOW\",\"polarizationScore\":1,\"description\":\"secret\"}");
  assertThrows(IllegalArgumentException.class,()->service.process(json));
 }
}
