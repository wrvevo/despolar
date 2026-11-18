package br.com.despolar.domain;
import br.com.despolar.domain.monitor.MonitoringPolicy;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;
class MonitoringPolicyTest {
 @Test void idempotentFourHourWindow(){
  assertEquals(Instant.parse("2026-10-31T08:00:00Z"),
   MonitoringPolicy.bucketStart(Instant.parse("2026-10-31T09:37:00Z")));
 }
 @Test void noTrendWithMissingScore(){
  assertEquals("NO_COMPARISON",MonitoringPolicy.trend(null,40));
  assertEquals("UP",MonitoringPolicy.trend(40,55));
 }
}
