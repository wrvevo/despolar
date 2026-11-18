package br.com.despolar.worker.application;
import com.fasterxml.jackson.databind.JsonNode;
public interface AnalysisEventUseCase {
  void process(JsonNode metadata);
}
