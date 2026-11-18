package br.com.despolar.engine;
import org.junit.jupiter.api.Test;
import br.com.despolar.engine.application.port.out.AiContentPort;
import br.com.despolar.engine.adapter.out.ai.DisabledAiAdapter;
import static org.junit.jupiter.api.Assertions.*;
class ContextualInterpretationContractTest {
 @Test void aiDisabledDoesNotClaimFalseInformation(){
  AiContentPort adapter=new DisabledAiAdapter();
  var result=adapter.evaluate("Governo e eleições", "",null,null);
  assertFalse(result.analyzed());
  assertTrue(result.factualClaims().isEmpty());
 }
}
