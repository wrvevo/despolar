package br.com.despolar.application.port.out;
import br.com.despolar.domain.PolarizationRules;
/** Analisa uma evidência textual, sem armazenar o conteúdo. */
public interface MonitorScoringPort {
 record Score(int value,int politicalTopics,int signalCount,String method){}
 Score score(String text,PolarizationRules.Assessment heuristic);
}
