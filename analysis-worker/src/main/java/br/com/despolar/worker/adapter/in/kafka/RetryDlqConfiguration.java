package br.com.despolar.worker.adapter.in.kafka;
import org.apache.kafka.common.TopicPartition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.util.backoff.FixedBackOff;
@Configuration
public class RetryDlqConfiguration {
  @Bean DefaultErrorHandler workerErrors(KafkaTemplate<String,String> template) {
    // 3 delivery attempts total; DLQ topic must exist and be monitored.
    var deadLetter = new DeadLetterPublishingRecoverer(template,
        (record,error)->new TopicPartition(record.topic()+".DLT",record.partition()));
    return new DefaultErrorHandler(deadLetter,new FixedBackOff(1000L,2L));
  }
}
