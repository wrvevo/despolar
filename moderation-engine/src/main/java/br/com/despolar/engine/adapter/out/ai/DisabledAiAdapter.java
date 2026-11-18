package br.com.despolar.engine.adapter.out.ai;
import br.com.despolar.engine.application.port.out.AiContentPort;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import java.util.List;
@Component
@ConditionalOnProperty(prefix="despolar.ai", name="enabled", havingValue="false", matchIfMissing=true)
public class DisabledAiAdapter implements AiContentPort {
 public Assessment evaluate(String description,String extracted,byte[] image,String mime){
   return new Assessment(false,false,null,"NOT_EVALUATED","IA desabilitada: configure AI_ENABLED e OPENAI_API_KEY.",List.of(),List.of(),false,"disabled");
 }
}
