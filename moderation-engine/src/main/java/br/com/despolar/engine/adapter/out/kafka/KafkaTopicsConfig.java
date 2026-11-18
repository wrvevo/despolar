package br.com.despolar.engine.adapter.out.kafka;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
@Configuration
@ConditionalOnProperty(prefix="despolar.events",name="kafka-enabled",havingValue="true")
public class KafkaTopicsConfig {
  @Bean NewTopic analysisDeadLetterTopic(@Value("${despolar.kafka.topics.analysis-completed}") String name) {
    return TopicBuilder.name(name+".DLT").partitions(3).replicas(1).build();
  }
  @Bean NewTopic analysisCompletedTopic(@Value("${despolar.kafka.topics.analysis-completed}") String name) {
     return TopicBuilder.name(name).partitions(3).replicas(1).build(); // Only for local 1-broker cluster
  }
}
