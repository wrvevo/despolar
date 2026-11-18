package br.com.despolar.adapter.out.ai;
import br.com.despolar.application.port.out.MonitorScoringPort;
import br.com.despolar.domain.PolarizationRules;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
@Component
@ConditionalOnProperty(prefix="despolar.monitor.ai",name="enabled",havingValue="false",matchIfMissing=true)
public final class HeuristicMonitoringAdapter implements MonitorScoringPort {
 @Override public Score score(String text,PolarizationRules.Assessment heuristic){
  return new Score(heuristic.score(),heuristic.politicalPosts(),heuristic.signals().size(),"HEURISTIC");
 }
}
