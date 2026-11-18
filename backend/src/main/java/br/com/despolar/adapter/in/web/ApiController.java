package br.com.despolar.adapter.in.web;
import br.com.despolar.adapter.out.persistence.Store;
import br.com.despolar.application.legacy.*;
import br.com.despolar.domain.PolarizationRules;
import br.com.despolar.application.port.in.GetAccountDashboardUseCase;


import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import java.io.IOException;
import java.util.*;

@RestController
@RequestMapping("/api")
public class ApiController {
  private final GetAccountDashboardUseCase dashboard; private final Store store;private final ImportService importer;private final SafetyService safety;private final PolarizationService polarization;private final StoryOcrService ocr;private final FactCheckService factChecks;
  public ApiController(GetAccountDashboardUseCase dashboard,Store store,ImportService importer,SafetyService safety,PolarizationService polarization,StoryOcrService ocr,FactCheckService factChecks){this.dashboard=dashboard;this.store=store;this.importer=importer;this.safety=safety;this.polarization=polarization;this.ocr=ocr;this.factChecks=factChecks;}
  @GetMapping("/health") public Map<String,Object> health(){return Map.of("ok",true,"app","despolar-local");}
  @GetMapping("/accounts") public Object accounts(){return store.accounts();}
  @PostMapping("/imports") public Object upload(@RequestParam String username,@RequestParam MultipartFile file) throws IOException{return importer.load(username,file);}
  @PostMapping("/accounts/{id}/legacy") public Object legacy(@PathVariable long id,@RequestParam MultipartFile file) throws IOException{return importer.legacy(id,file);}
  @GetMapping("/accounts/{id}/safety") public Object safetyStatus(@PathVariable long id){return safety.get(id);}
  @PutMapping("/accounts/{id}/safety") public Object safetyUpdate(@PathVariable long id,@RequestBody Map<String,Integer> body){return safety.update(id,body);}
  @PostMapping("/accounts/{id}/safety/acknowledge") public Object safetyAcknowledge(@PathVariable long id,@RequestBody Map<String,String> body){return safety.acknowledge(id,body.get("confirmation"));}
  @PostMapping("/operations/{id}/safety/permit") public Object safetyPermit(@PathVariable long id,@RequestBody Map<String,String> body){return safety.permit(id,ImportService.normalized(body.get("username")));}
  @PostMapping("/operations/{id}/safety/hold") public Object safetyHold(@PathVariable long id,@RequestBody Map<String,String> body){return safety.hold(id,body.getOrDefault("reason","Bloqueio ou ação recusada"));}
  @GetMapping("/accounts/{id}/polarization") public Object analyzed(@PathVariable long id,@RequestParam(defaultValue="0") int minimum){return polarization.list(id,minimum);}
  @GetMapping("/accounts/{id}/polarization/{username}/history") public Object polarizationHistory(
      @PathVariable long id,@PathVariable String username,@RequestParam(defaultValue="100") int limit){
    return polarization.history(id,ImportService.normalized(username),limit);
  }
  @PostMapping("/accounts/{id}/polarization/story/ocr") public Object extractStoryText(
    @PathVariable long id,@RequestParam("file") MultipartFile file) throws IOException {
    store.accountName(id);
    return ocr.extract(file);
  }
  @PostMapping("/accounts/{id}/polarization/analyze-mixed") public Object analyzeMixed(
    @PathVariable long id,@RequestBody Map<String,Object> body){
    return polarization.analyzeMixed(id,ImportService.normalized(String.valueOf(body.get("username"))),
      parseTexts(body.get("posts"),"posts"),parseTexts(body.get("stories"),"stories"));
  }
  private static List<String> parseTexts(Object raw,String field){
    if(raw==null)return List.of();
    if(!(raw instanceof List<?> values)||values.stream().anyMatch(x->!(x instanceof String)))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST,field+" deve ser lista de textos");
    return values.stream().map(String::valueOf).toList();
  }
  @PostMapping("/accounts/{id}/polarization/analyze") public Object analyzeContent(@PathVariable long id,@RequestBody Map<String,Object> body){
    Object raw=body.get("posts");if(!(raw instanceof List<?> values))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"posts deve ser uma lista de textos");
    if(values.stream().anyMatch(x->!(x instanceof String)))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Cada postagem deve ser texto");
    return polarization.analyze(id,ImportService.normalized(String.valueOf(body.get("username"))),values.stream().map(String::valueOf).toList());
  }
  @PostMapping("/accounts/{id}/polarization/{username}/approve") public Object approveContent(@PathVariable long id,@PathVariable String username,@RequestBody Map<String,Boolean> body){
    return polarization.approve(id,ImportService.normalized(username),Boolean.TRUE.equals(body.get("approved")));
  }
  @GetMapping("/accounts/{id}/fact-checks/flagged") public Object factFlagged(@PathVariable long id){return factChecks.flagged(id);}
  @GetMapping("/accounts/{id}/fact-checks/{username}") public Object factList(@PathVariable long id,@PathVariable String username){
    return factChecks.list(id,ImportService.normalized(username));
  }
  @PostMapping("/accounts/{id}/fact-checks/{username}") public Object factCreate(@PathVariable long id,@PathVariable String username,@RequestBody Map<String,Object> body){
    return factChecks.create(id,ImportService.normalized(username),body);
  }
  @PatchMapping("/accounts/{id}/fact-checks/{checkId}") public Object factCorrect(@PathVariable long id,@PathVariable long checkId,@RequestBody Map<String,Object> body){
    return factChecks.correct(id,checkId,body);
  }
  @GetMapping("/accounts/{id}/fact-checks/audit/{checkId}") public Object factAudit(@PathVariable long id,@PathVariable long checkId){
    return factChecks.audit(id,checkId);
  }
  @GetMapping("/accounts/{id}/summary") public Object summary(@PathVariable long id){return dashboard.summary(id);}
  @GetMapping("/accounts/{id}/profiles") public Object profiles(@PathVariable long id,@RequestParam(defaultValue="ALL")String status,@RequestParam(defaultValue="")String search,@RequestParam(defaultValue="0")int page,@RequestParam(defaultValue="50")int size){
    return dashboard.profiles(id,status,search,page,size);
  }
  @PostMapping("/accounts/{id}/profiles/{username}/status") public Object status(@PathVariable long id,@PathVariable String username,@RequestBody Map<String,String> body){
    store.status(id,ImportService.normalized(username),body.get("status"));return Map.of("ok",true);
  }
  @GetMapping("/accounts/{id}/events") public Object events(@PathVariable long id){return store.events(id);}
  @PostMapping("/accounts/{id}/operations") public Object create(@PathVariable long id,@RequestBody Map<String,Object> body){
    String targets=String.valueOf(body.getOrDefault("targets","BOTH")),mode=String.valueOf(body.getOrDefault("mode","SIMULATE"));
    int count;
    try {count=Integer.parseInt(String.valueOf(body.getOrDefault("count",10)));}
    catch(Exception e){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Quantidade inválida");}
    if("LIVE".equals(mode)&&safety.get(id).get("holdSince")!=null) throw new ResponseStatusException(HttpStatus.CONFLICT,"Proteção ativa. Consulte Status da Conta e confirme a liberação antes de uma nova operação.");
    Integer minimum=null;
    if(body.get("minPolarization")!=null){
      try {minimum=Integer.parseInt(String.valueOf(body.get("minPolarization")));}catch(Exception ex){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Termômetro inválido");}
      if(minimum<0||minimum>100)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Termômetro deve estar entre 0 e 100");
    }
    return Map.of("id",store.start(id,targets,count,mode,minimum));
  }
  @GetMapping("/operations/{id}") public Object operation(@PathVariable long id){return store.operation(id);}
  @GetMapping("/operations/{id}/items") public Object items(@PathVariable long id){return store.operationItems(id);}
  @PostMapping("/operations/{id}/pause") public Object pause(@PathVariable long id){store.requestPause(id);return Map.of("ok",true);}
  @PostMapping("/operations/{id}/finish") public Object finish(@PathVariable long id,@RequestBody Map<String,String> body){
    store.finish(id,body.getOrDefault("status","PAUSED"),body.getOrDefault("message",""));return Map.of("ok",true);
  }
  @PostMapping("/agent/claim") public Object claim(){return store.claim();}
  @PostMapping("/operations/{id}/report") public Object report(@PathVariable long id,@RequestBody Map<String,String> body){
    String username=ImportService.normalized(body.get("username"));
    store.report(id,username,body.getOrDefault("outcome","REVIEW"),body.getOrDefault("message",""));return Map.of("ok",true);
  }
  @ExceptionHandler(ResponseStatusException.class)
  public ResponseEntity<Map<String,Object>> handle(ResponseStatusException e){return ResponseEntity.status(e.getStatusCode()).body(Map.of("error",e.getReason()==null?"Erro":e.getReason()));}
}
