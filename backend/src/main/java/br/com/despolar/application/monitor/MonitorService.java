package br.com.despolar.application.monitor;

import br.com.despolar.application.port.in.MonitorUseCase;
import br.com.despolar.application.port.out.MonitorRepositoryPort;
import br.com.despolar.application.port.out.MonitorScoringPort;
import br.com.despolar.domain.PolarizationRules;
import br.com.despolar.domain.monitor.MonitoringPolicy;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.beans.factory.annotation.Value;
import java.nio.charset.StandardCharsets;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.time.Clock;
import java.time.Instant;
import java.util.*;

/** Programa ciclos de 4 h e pontua evidencias RECEBIDAS por fontes autorizadas.
 * Nao acessa perfis privados, nao infere identidade ou orientacao politica. */
@Service
public class MonitorService implements MonitorUseCase {
  private final MonitorRepositoryPort repo;
  private final MonitorScoringPort scoring;
  private final MeterRegistry meters;
  private final TransactionTemplate tx;
  private final Clock clock=Clock.systemUTC();
  private final String secret;
  public MonitorService(MonitorRepositoryPort repo,MonitorScoringPort scoring,MeterRegistry meters,PlatformTransactionManager manager,
          @Value("${despolar.monitor.fingerprint-secret:}") String secret) {
    this.repo=repo;this.scoring=scoring;this.meters=meters;this.secret=secret;this.tx=new TransactionTemplate(manager);
  }
  @Override @Transactional
  public Map<String,Object> ingest(long accountId,String username,String type,List<String> texts) {
    if(username==null||!username.matches("[a-z0-9._]{1,30}")) throw bad("Usuario invalido");
    if(!Set.of("POST","STORY").contains(type))throw bad("Tipo permitido: POST ou STORY");
    if(!repo.importedActiveProfile(accountId,username))
      throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Perfil nao esta na exportacao ativa");
    if(secret==null||secret.length()<16)
      throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Configure MONITOR_FINGERPRINT_SECRET com pelo menos 16 caracteres");
    PolarizationRules.Assessment result;
    try { result=PolarizationRules.assess(texts); }
    catch(IllegalArgumentException ex){throw bad(ex.getMessage());}
    int accepted=0;
    for(int i=0;i<texts.size();i++) {
      // HMAC evita que hashes simples de textos publicados sejam facilmente atacados por dicionario.
      String hash=fingerprint(accountId,username,type,texts.get(i));
      PolarizationRules.Assessment sample=PolarizationRules.assess(List.of(texts.get(i)));
      MonitorScoringPort.Score evaluated=scoring.score(texts.get(i),sample);
      if(repo.addEvidence(accountId,username,type,hash,evaluated))accepted++;
    }
    meters.counter("despolar_monitor_evidence_total","type",type).increment(accepted);
    return Map.of("username",username,"received",texts.size(),"newEvidence",accepted,
      "duplicate",texts.size()-accepted,"scoreOfThisSubmission",result.score(),
      "note","Metrica textual heuristica, nao verificacao automatica de noticias falsas. Nao guarda texto bruto.");
  }
  private String fingerprint(long accountId,String username,String type,String value) {
    try {
      Mac mac=Mac.getInstance("HmacSHA256");
      mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8),"HmacSHA256"));
      byte[] digest=mac.doFinal((accountId+"|"+username+"|"+type+"|"+value.trim()).getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(digest);
    } catch(Exception e){throw new IllegalStateException("Falha ao calcular fingerprint",e);}
  }
  private static ResponseStatusException bad(String message){return new ResponseStatusException(HttpStatus.BAD_REQUEST,message);}
  @Override @Transactional
  public Map<String,Object> run(long accountId) {
    if(!repo.monitoringEnabled(accountId))throw new ResponseStatusException(HttpStatus.CONFLICT,"Monitoramento desativado para a conta");
    Instant now=clock.instant();
    Instant bucket=MonitoringPolicy.bucketStart(now);
    Instant since=bucket.minusSeconds(MonitoringPolicy.INTERVAL_HOURS*3600L);
    // Um ciclo por janela de 4 h, inclusive quando duas instancias estao ativas.
    long id=repo.createRun(accountId,bucket,now,since);
    if(id==0)return Map.of("status","ALREADY_EXECUTED","bucketStart",bucket.toString());
    int total=repo.snapshot(id,accountId,since,bucket);
    repo.finish(id,total);
    meters.counter("despolar_monitor_runs_total","result","COMPLETED").increment();
    meters.summary("despolar_monitor_profiles_per_run").record(total);
    return Map.of("status","COMPLETED","runId",id,"profilesScanned",total,
      "bucketStart",bucket.toString(),"monitorWindowStart",since.toString(),"monitorWindowEnd",bucket.toString());
  }
  @Override public int runAllDueAccounts() {
    int processed=0;
    for(Long id:repo.enabledAccounts()) {
      try {
        Boolean completed=tx.execute(status -> "COMPLETED".equals(run(id).get("status")));
        if(Boolean.TRUE.equals(completed)) processed++;
      } catch(Exception e) {
        meters.counter("despolar_monitor_runs_total","result","FAILED").increment();
        org.slf4j.LoggerFactory.getLogger(getClass()).warn("Falha no ciclo da conta id={} tipo={}",id,e.getClass().getSimpleName());
      }
    }
    return processed;
  }
  @Override public List<Map<String,Object>> recent(long accountId,int limit){return repo.runs(accountId,Math.clamp(limit,1,60));}
  @Override public Map<String,Object> profile(long accountId,String username,int limit){
    if(!repo.importedActiveProfile(accountId,username))throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Perfil nao importado");
    return Map.of("username",username,"history",repo.profileHistory(accountId,username,Math.clamp(limit,1,150)));
  }
  @Override public Map<String,Object> config(long accountId){return repo.settings(accountId);}
  @Override @Transactional public Map<String,Object> configure(long accountId,boolean enabled){repo.configure(accountId,enabled);return repo.settings(accountId);}
}
