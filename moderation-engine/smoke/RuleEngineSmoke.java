import br.com.despolar.engine.domain.RuleEngine;
import java.util.List;
public class RuleEngineSmoke {
  static void check(boolean condition,String name) {if(!condition)throw new AssertionError(name);System.out.println("PASS "+name);}
  public static void main(String[] args) {
    var calm=RuleEngine.assess("Precisamos discutir a reforma tributária com respeito.","",List.of());
    check(calm.polarizationScore()==0 && calm.decision().equals("ALLOW"),"political speech with no hostile rhetoric is allowed");
    var polar=RuleEngine.assess("O governo e as eleições: todos eles são vermes e imbecis", "",List.of());
    check(polar.polarizationScore()>=50 && polar.decision().equals("REVIEW"),"hostile political rhetoric triggers review");
    var nonpolitical=RuleEngine.assess("Que idiotas nesse jogo de futebol!","",List.of());
    check(nonpolitical.polarizationScore()==0,"nonpolitical insult does not inflate political score");
    var threat=RuleEngine.assess("Vou matar você","",List.of());
    check(threat.decision().equals("REVIEW") && threat.policyRiskScore()>=70,"credible threat requires human review");
    var media=RuleEngine.assess("Uma boa tarde a todos", "",List.of("IMAGE_VISUAL_SEMANTICS_NOT_ANALYZED"));
    check(media.decision().equals("REVIEW"),"unassessed media never auto-approved");
    check(!calm.contentStored(),"response declares no persistence");
    var empty=RuleEngine.assess("","",List.of());
    check(empty.decision().equals("REVIEW"),"empty content cannot auto-pass");
  }
}
