package br.com.despolar.worker.adapter.in.kafka;
import br.com.despolar.worker.application.AnalysisEventUseCase;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
@Component
public class AnalysisKafkaListener {
  private final ObjectMapper mapper;
  private final AnalysisEventUseCase useCase;
  public AnalysisKafkaListener(ObjectMapper mapper,AnalysisEventUseCase useCase){this.mapper=mapper;this.useCase=useCase;}
  @KafkaListener(topics="${despolar.kafka.topics.analysis-completed}",groupId="${spring.kafka.consumer.group-id}")
  public void consume(String json) throws Exception {useCase.process(mapper.readTree(json));}
}
