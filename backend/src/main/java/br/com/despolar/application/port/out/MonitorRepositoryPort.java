package br.com.despolar.application.port.out;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import br.com.despolar.application.port.out.MonitorScoringPort;

/** Toda persistencia fica atras desta porta. Nenhum texto ou midia bruta e salvo. */
public interface MonitorRepositoryPort {
  boolean importedActiveProfile(long accountId,String username);
  boolean addEvidence(long accountId,String username,String kind,String fingerprint,MonitorScoringPort.Score score);
  List<Long> enabledAccounts();
  boolean monitoringEnabled(long accountId);
  void configure(long accountId,boolean enabled);
  long createRun(long accountId,Instant bucket,Instant start,Instant end);
  int snapshot(long runId,long accountId,Instant since,Instant until);
  void finish(long runId,int total);
  List<Map<String,Object>> runs(long accountId,int limit);
  List<Map<String,Object>> profileHistory(long accountId,String username,int limit);
  Map<String,Object> settings(long accountId);
}
