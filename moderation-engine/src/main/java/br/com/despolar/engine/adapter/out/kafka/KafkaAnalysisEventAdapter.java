package br.com.despolar.engine.adapter.out.kafka;
import br.com.despolar.engine.application.port.out.AnalysisEventPort;
import br.com.despolar.engine.domain.AnalysisCompleted;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Component
@ConditionalOnProperty(prefix="despolar.events",name="kafka-enabled",havingValue="true")
public class KafkaAnalysisEventAdapter implements AnalysisEventPort {
  private static final Logger log=LoggerFactory.getLogger(KafkaAnalysisEventAdapter.class);
  private final KafkaTemplate<String,AnalysisCompleted> kafka;
  private final MeterRegistry meter;
  private final String topic;
  public KafkaAnalysisEventAdapter(KafkaTemplate<String,AnalysisCompleted> kafka,MeterRegistry meter,
     @Value("${despolar.kafka.topics.analysis-completed}") String topic) {
     this.kafka=kafka;this.meter=meter;this.topic=topic;
  }
  @Override public void publish(AnalysisCompleted event) {
    try {
      kafka.send(topic,event.analysisId(),event).whenComplete((result,error)->{
        if(error!=null) {
          meter.counter("despolar.kafka.publish.total","outcome","failure").increment();
          log.warn("Falha ao publicar evento anonimo de analise id={}",event.analysisId());
        } else meter.counter("despolar.kafka.publish.total","outcome","success").increment();
      });
    } catch(Exception ex) {
      meter.counter("despolar.kafka.publish.total","outcome","failure").increment();
      log.warn("Broker indisponivel; resultado HTTP nao foi perdido; evento pode nao ser entregue id={}",event.analysisId());
    }
  }
}
