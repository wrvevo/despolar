package br.com.despolar.engine;
import br.com.despolar.engine.application.port.in.AnalyzePublicationUseCase;
import br.com.despolar.engine.application.port.out.MediaInspectorPort;
import br.com.despolar.engine.domain.AnalysisCompleted;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class HexagonalContractTest {
  @Test void mediaPortHasNoExternalFrameworkType() {
    assertEquals("java.lang.String",MediaInspectorPort.Inspection.class.getRecordComponents()[0].getType().getName());
    assertNotNull(AnalyzePublicationUseCase.Command.class.getRecordComponents());
  }
  @Test void emittedEventDoesNotContainPayloadFields() {
    var names=java.util.Arrays.stream(AnalysisCompleted.class.getRecordComponents()).map(x->x.getName()).toList();
    for(String forbidden:List.of("description","image","video","extractedText","username","url","email","rawPayload"))
       assertFalse(names.contains(forbidden),forbidden);
  }
}
