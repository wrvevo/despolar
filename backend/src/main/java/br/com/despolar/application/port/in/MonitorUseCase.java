package br.com.despolar.application.port.in;
import java.util.List;
import java.util.Map;

/** Porta de entrada do monitoramento, independente de HTTP e agendador. */
public interface MonitorUseCase {
  Map<String,Object> ingest(long accountId,String username,String type,List<String> texts);
  Map<String,Object> run(long accountId);
  List<Map<String,Object>> recent(long accountId,int limit);
  Map<String,Object> profile(long accountId,String username,int limit);
  Map<String,Object> config(long accountId);
  Map<String,Object> configure(long accountId,boolean enabled);
  int runAllDueAccounts();
}
