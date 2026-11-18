package br.com.despolar.adapter.out.ai;
import br.com.despolar.application.port.out.MonitorScoringPort;
import br.com.despolar.domain.PolarizationRules;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/** Reutiliza a Analysis Engine, sem armazenar a entrada. Fallback conservador em falha. */
@Component
@ConditionalOnProperty(prefix="despolar.monitor.ai",name="enabled",havingValue="true")
public final class EngineMonitoringAdapter implements MonitorScoringPort {
 private final URI engine;
 private final HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
 private final ObjectMapper mapper=new ObjectMapper();
 public EngineMonitoringAdapter(@Value("${despolar.monitor.ai.url:http://analysis-engine:8080/v1/analyze}") String endpoint){
  this.engine=URI.create(endpoint);
 }
 @Override public Score score(String text,PolarizationRules.Assessment fallback){
  try {
   String boundary="---despolar-evidence";
   String body="--"+boundary+"\r\nContent-Disposition: form-data; name=\"description\"\r\n\r\n"+
      text+"\r\n--"+boundary+"--\r\n";
   var request=HttpRequest.newBuilder(engine).timeout(Duration.ofSeconds(55))
      .header("Content-Type","multipart/form-data; boundary="+boundary)
      .POST(HttpRequest.BodyPublishers.ofString(body,StandardCharsets.UTF_8)).build();
   var response=http.send(request,HttpResponse.BodyHandlers.ofString());
   if(response.statusCode()!=200) return local(fallback);
   JsonNode json=mapper.readTree(response.body());
   if(!json.path("ai").path("analyzed").asBoolean(false))return local(fallback);
   int score=json.path("polarizationScore").asInt(-1);
   if(score<0||score>100)return local(fallback);
   return new Score(score,fallback.politicalPosts(),fallback.signals().size(),"AI_CONTEXT");
  }catch(Exception ex){return local(fallback);}
 }
 private Score local(PolarizationRules.Assessment h){return new Score(h.score(),h.politicalPosts(),h.signals().size(),"HEURISTIC");}
}
