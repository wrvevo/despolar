package br.com.despolar.engine.application.port.out;
import java.util.List;

/** Análise de discurso no conteúdo, não do posicionamento ou caráter do autor. */
public interface AiContentPort {
 record Assessment(boolean enabled, boolean analyzed, Integer polarizationScore,
      String confidence, String explanation, List<String> indicators,
      List<String> factualClaims, boolean requiresFactCheck, String modelVersion) {}
 Assessment evaluate(String description, String extractedText, byte[] image, String imageMime);
}
