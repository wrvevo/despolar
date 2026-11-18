package br.com.despolar.engine.application.port.out;
import br.com.despolar.engine.domain.AnalysisCompleted;
public interface AnalysisEventPort {
    void publish(AnalysisCompleted event);
}
