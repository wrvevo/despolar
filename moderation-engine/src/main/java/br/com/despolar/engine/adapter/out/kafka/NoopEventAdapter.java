package br.com.despolar.engine.adapter.out.kafka;
import br.com.despolar.engine.application.port.out.AnalysisEventPort;
import br.com.despolar.engine.domain.AnalysisCompleted;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
@Component
@ConditionalOnProperty(prefix="despolar.events",name="kafka-enabled",havingValue="false",matchIfMissing=true)
public class NoopEventAdapter implements AnalysisEventPort {
  @Override public void publish(AnalysisCompleted event) { /* modo sem broker */ }
}
