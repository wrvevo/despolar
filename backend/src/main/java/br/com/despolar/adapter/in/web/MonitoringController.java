package br.com.despolar.adapter.in.web;
import br.com.despolar.application.port.in.MonitorUseCase;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/accounts/{accountId}/monitor")
public class MonitoringController {
  private final MonitorUseCase monitor;
  public MonitoringController(MonitorUseCase monitor){this.monitor=monitor;}
  @GetMapping("/config") public Object config(@PathVariable long accountId){return monitor.config(accountId);}
  @PutMapping("/config") public Object setConfig(@PathVariable long accountId,@RequestBody Map<String,Object> body){
    if(!(body.get("enabled") instanceof Boolean enabled))throw new IllegalArgumentException("enabled deve ser booleano");
    return monitor.configure(accountId,enabled);
  }
  @GetMapping("/runs") public Object runs(@PathVariable long accountId,@RequestParam(defaultValue="12") int limit){return monitor.recent(accountId,limit);}
  @GetMapping("/profiles/{username}") public Object history(@PathVariable long accountId,@PathVariable String username,
                 @RequestParam(defaultValue="50") int limit){return monitor.profile(accountId,username,limit);}
  @PostMapping("/run") public Object run(@PathVariable long accountId){return monitor.run(accountId);}
  /** Conteudo autorizado, recebido e reduzido imediatamente a metricas. Nao armazena texto. */
  @PostMapping("/evidence") public Object ingest(@PathVariable long accountId,@RequestBody EvidenceRequest payload){
    return monitor.ingest(accountId,payload.username(),payload.type(),payload.texts());
  }
  public record EvidenceRequest(String username,String type,List<String> texts){}
}
