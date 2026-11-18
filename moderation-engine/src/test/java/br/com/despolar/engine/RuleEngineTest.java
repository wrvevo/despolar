package br.com.despolar.engine;

import org.junit.jupiter.api.Test;
import br.com.despolar.engine.domain.RuleEngine;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class RuleEngineTest {
  @Test void politicalTopicWithoutHostilityDoesNotInflateScore() {
    var r = RuleEngine.assess("Debatamos as eleições com respeito.","",List.of());
    assertEquals(0,r.polarizationScore());
    assertEquals("ALLOW",r.decision());
  }
  @Test void confrontationalPoliticalTextRequiresReview() {
    var r=RuleEngine.assess("O governo: todos eles são vermes e idiotas!","",List.of());
    assertTrue(r.polarizationScore()>=50);assertEquals("REVIEW",r.decision());
  }
  @Test void neutralImageRequiresReviewBecauseScenesAreUnknown(){
    var r=RuleEngine.assess("Um dia de sol","",List.of("IMAGE_VISUAL_SEMANTICS_NOT_ANALYZED"));
    assertEquals("REVIEW",r.decision());
  }
  @Test void violenceSignalRequiresReviewWithoutPoliticalLabel(){
    var r=RuleEngine.assess("Vou matar você","",List.of());
    assertEquals("REVIEW",r.decision()); assertTrue(r.policyRiskScore()>=70);
  }
  @Test void opinionsAndIdentityAreNotInferred(){
    var r=RuleEngine.assess("A democracia é importante.","",List.of());
    assertEquals(0,r.polarizationScore());assertTrue(r.signals().isEmpty());
  }
}
