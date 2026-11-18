package br.com.despolar.adapter.out.persistence;
import br.com.despolar.adapter.out.persistence.Store;
import br.com.despolar.application.legacy.*;
import br.com.despolar.domain.PolarizationRules;


import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.*;

@Repository
public class Store {
  private final JdbcTemplate db;
  public Store(JdbcTemplate db) { this.db=db; }
  private Map<String,Object> map(ResultSet rs, int n) throws SQLException {
    Map<String,Object> out=new LinkedHashMap<>(); var meta=rs.getMetaData();
    for(int i=1;i<=meta.getColumnCount();i++) out.put(meta.getColumnLabel(i),rs.getObject(i));
    return out;
  }
  public List<Map<String,Object>> accounts() {
    return db.query("SELECT * FROM accounts ORDER BY imported_at DESC NULLS LAST,id DESC",this::map);
  }
  public String accountName(long id) {
    List<String> names=db.queryForList("SELECT username FROM accounts WHERE id=?",String.class,id);
    if(names.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Conta não encontrada");
    return names.getFirst();
  }
  @Transactional
  public long account(String username) {
    db.update("INSERT INTO accounts(username) VALUES (?) ON CONFLICT(username) DO NOTHING", username);
    return Objects.requireNonNull(db.queryForObject("SELECT id FROM accounts WHERE username=?",Long.class,username));
  }
  public record Relation(String username,boolean follows,boolean followedBy) {}
  @Transactional
  public void importRelations(long accountId,Collection<Relation> relations,String filename,int followers,int following) {
    if(hasActiveOperation(accountId)) throw new ResponseStatusException(HttpStatus.CONFLICT,"Pause/finalize a operação antes de importar outra exportação");
    db.update("UPDATE profiles SET active=false WHERE account_id=?",accountId);
    String sql="""
      INSERT INTO profiles(account_id,username,follows,followed_by,active,status)
      VALUES (?,?,?,?,true,?)
      ON CONFLICT(account_id,username) DO UPDATE SET follows=EXCLUDED.follows,
      followed_by=EXCLUDED.followed_by, active=true,
      status=CASE
        WHEN EXCLUDED.status IN ('MUTUAL','FOLLOWER_ONLY') THEN EXCLUDED.status
        WHEN profiles.status IN ('PROTECTED','REMOVED','REVIEW','UNAVAILABLE') THEN profiles.status
        ELSE EXCLUDED.status END, updated_at=NOW()
      """;
    for (Relation r:relations) {
      String status=r.follows()&&r.followedBy()?"MUTUAL":r.follows()?"PENDING":"FOLLOWER_ONLY";
      db.update(sql,accountId,r.username(),r.follows(),r.followedBy(),status);
    }
    db.update("UPDATE accounts SET imported_at=NOW() WHERE id=?",accountId);
    db.update("INSERT INTO imports(account_id,filename,follower_count,following_count) VALUES (?,?,?,?)",accountId,filename,followers,following);
    event(accountId,null,null,"IMPORT",filename+": "+followers+" seguidores / "+following+" seguindo");
  }
  public Map<String,Object> summary(long accountId) {
    Map<String,Object> result=new LinkedHashMap<>();result.put("username",accountName(accountId));
    result.putAll(db.queryForMap("""
      SELECT count(*) FILTER(WHERE follows) AS following,
             count(*) FILTER(WHERE followed_by) AS followers,
             count(*) FILTER(WHERE follows AND followed_by) AS mutual,
             count(*) FILTER(WHERE follows AND NOT followed_by) AS nonreciprocal,
             count(*) FILTER(WHERE status='PENDING') AS pending,
             count(*) FILTER(WHERE status='REVIEW') AS review,
             count(*) FILTER(WHERE status='REMOVED') AS removed,
             count(*) FILTER(WHERE status='PROTECTED') AS protected,
             count(*) FILTER(WHERE status='UNAVAILABLE') AS unavailable
      FROM profiles WHERE account_id=? AND active=true
      """,accountId));
    result.put("latestOperation",latestOperation(accountId));
    result.put("lastImport",db.query("SELECT filename,imported_at FROM imports WHERE account_id=? ORDER BY id DESC LIMIT 1",this::map,accountId).stream().findFirst().orElse(null));
    return result;
  }
  public List<Map<String,Object>> profiles(long accountId,String status,String search,int page,int size) {
    accountName(accountId);
    String filter=" WHERE account_id=? AND active=true "; List<Object> args=new ArrayList<>(List.of(accountId));
    if(status!=null&&!status.isBlank()&&!status.equals("ALL")) {filter+=" AND status=? ";args.add(status);}
    if(search!=null&&!search.isBlank()) {filter+=" AND username ILIKE ? ";args.add("%"+search.trim()+"%");}
    args.add(size);args.add(page*size);
    return db.query("""
      SELECT p.username,p.follows,p.followed_by,p.status,p.attempts,p.last_error,p.updated_at,
      c.score AS polarization_score,c.sample_count AS polarization_sample_count,
      c.approved_for_review AS polarization_approved,
      (SELECT COUNT(*) FROM fact_checks f WHERE f.account_id=p.account_id AND f.username=p.username AND f.verdict='FALSE_VERIFIED') AS false_claims_verified
      FROM profiles p
      LEFT JOIN content_assessments c ON c.account_id=p.account_id AND c.username=p.username """+
      filter.replace("account_id=?","p.account_id=?").replace("active=true","p.active=true").replace(" AND status=?"," AND p.status=?").replace(" AND username ILIKE ?"," AND p.username ILIKE ?")+
      " ORDER BY p.username LIMIT ? OFFSET ?",this::map,args.toArray());
  }
  @Transactional
  public void status(long accountId,String username,String status) {
    if(!Set.of("PENDING","REVIEW","REMOVED","PROTECTED","UNAVAILABLE").contains(status))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Status inválido");
    if(hasActiveOperation(accountId)) throw new ResponseStatusException(HttpStatus.CONFLICT,"Pause/finalize a operação antes de alterar os perfis");
    int n=db.update("""
      UPDATE profiles SET status=?,last_error=NULL,updated_at=NOW()
      WHERE account_id=? AND username=? AND active=true AND follows AND NOT followed_by
      """,status,accountId,username);
    if(n==0) throw new ResponseStatusException(HttpStatus.CONFLICT,"Perfil inexistente ou recíproco");
    event(accountId,null,username,"STATUS","Estado atribuído manualmente: "+status);
  }
  @Transactional
  public int importLegacy(long accountId,Map<String,String> states) {
    accountName(accountId);
    if(hasActiveOperation(accountId)) throw new ResponseStatusException(HttpStatus.CONFLICT,"Pause/finalize a operação antes de migrar progresso");
    int count=0;
    for(var entry:states.entrySet()) {
      String state=switch(entry.getValue()) {
        case "done" -> "REMOVED";
        case "review" -> "REVIEW";
        case "keep" -> "PROTECTED";
        case "unavailable" -> "UNAVAILABLE";
        case "todo" -> "PENDING";
        default -> null;
      };
      if(state==null||!entry.getKey().matches("[a-z0-9._]{1,30}")) continue;
      count+=db.update("""
        UPDATE profiles SET status=?,last_error='Estado importado do histórico anterior; confirmação ao vivo não realizada',updated_at=NOW()
        WHERE account_id=? AND username=? AND active=true AND follows AND NOT followed_by""",state,accountId,entry.getKey());
    }
    event(accountId,null,null,"LEGACY_IMPORT",count+" estados migrados do histórico anterior");
    return count;
  }
  public boolean hasActiveOperation(long accountId) {
    Integer n=db.queryForObject("SELECT count(*) FROM operations WHERE account_id=? AND status IN ('QUEUED','RUNNING')",Integer.class,accountId);
    return n!=null&&n>0;
  }
  public List<String> queue(long accountId,String targets,int limit,Integer minimum) {
    String predicate=switch(targets) {
      case "PENDING" -> "status='PENDING'";
      case "REVIEW" -> "status='REVIEW'";
      case "BOTH" -> "status IN ('PENDING','REVIEW')";
      default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Fila inválida");
    };
    if(minimum==null) return db.queryForList("SELECT username FROM profiles WHERE account_id=? AND active=true AND follows AND NOT followed_by AND "+predicate+" ORDER BY username LIMIT ?",String.class,accountId,limit);
    // Filtro explícito sobre TEXTOS com avaliação previamente aprovada. Nunca infere ideologia política.
    String sql="SELECT p.username FROM profiles p JOIN content_assessments a "
      +"ON a.account_id=p.account_id AND a.username=p.username "
      +"WHERE p.account_id=? AND p.active AND p.follows AND NOT p.followed_by "
      +"AND "+predicate+" AND a.score>=? AND a.sample_count>=3 "
      +"AND a.approved_for_review=true ORDER BY a.score DESC,p.username LIMIT ?";
    return db.queryForList(sql,String.class,accountId,minimum,limit);
  }
  @Transactional
  public long start(long accountId,String targets,int limit,String mode,Integer minimum) {
    accountName(accountId);
    if(!Set.of("PENDING","REVIEW","BOTH").contains(targets)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Fila inválida");
    if(!Set.of("SIMULATE","LIVE").contains(mode)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Modo inválido");
    if(limit<1||limit>5000) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Quantidade deve ficar entre 1 e 5000");
    if(hasActiveOperation(accountId)) throw new ResponseStatusException(HttpStatus.CONFLICT,"Já existe operação em andamento");
    List<String> list=queue(accountId,targets,limit,minimum);
    if(list.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Não há perfis elegíveis para a fila");
    Long id=db.queryForObject("INSERT INTO operations(account_id,mode,targets,requested,status,message,min_polarization) VALUES (?,?,?, ?,'QUEUED','Aguardando agente',?) RETURNING id",Long.class,accountId,mode,targets,list.size(),minimum);
    for(String name:list) db.update("INSERT INTO operation_items(operation_id,username) VALUES (?,?)",id,name);
    event(accountId,id,null,"OPERATION_START",mode+": "+list.size()+" perfis; "+targets+(minimum==null?"":"; termômetro >= "+minimum+" (aprovados)"));
    return Objects.requireNonNull(id);
  }
  public Map<String,Object> latestOperation(long accountId) {
    return db.query("SELECT * FROM operations WHERE account_id=? ORDER BY id DESC LIMIT 1",this::map,accountId).stream().findFirst().orElse(null);
  }
  public Map<String,Object> operation(long id) {
    return db.query("SELECT * FROM operations WHERE id=?",this::map,id).stream().findFirst().orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Operação inexistente"));
  }
  public List<Map<String,Object>> operationItems(long id) {
    operation(id);
    return db.query("SELECT username,status,message,updated_at FROM operation_items WHERE operation_id=? ORDER BY username",this::map,id);
  }
  @Transactional
  public Map<String,Object> claim() {
    List<Map<String,Object>> ops=db.query("SELECT * FROM operations WHERE status='QUEUED' ORDER BY id LIMIT 1 FOR UPDATE SKIP LOCKED",this::map);
    if(ops.isEmpty()) return Map.of("available",false);
    var op=ops.getFirst();long id=((Number)op.get("id")).longValue();
    db.update("UPDATE operations SET status='RUNNING',message='Agente conectado' WHERE id=?",id);
    return operation(id);
  }
  @Transactional
  public void report(long operationId,String username,String outcome,String message) {
    Map<String,Object> op=operation(operationId);
    if(!"RUNNING".equals(op.get("status"))) throw new ResponseStatusException(HttpStatus.CONFLICT,"Operação não está rodando");
    if(!Set.of("SIMULATED","REMOVED","REVIEW","UNAVAILABLE").contains(outcome)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Resultado inválido");
    if("SIMULATE".equals(op.get("mode"))&&!"SIMULATED".equals(outcome)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Simulação não pode executar remoções");
    String msg=message==null?"":message.substring(0,Math.min(500,message.length()));
    int n=db.update("""
      UPDATE operation_items SET status=?,message=?,updated_at=NOW()
      WHERE operation_id=? AND username=? AND status='QUEUED'
      """,outcome,msg,operationId,username);
    if(n!=1) throw new ResponseStatusException(HttpStatus.CONFLICT,"Item já processado ou fora desta operação");
    long accountId=((Number)op.get("account_id")).longValue();
    if(!"SIMULATED".equals(outcome)) {
      db.update("""
        UPDATE profiles SET status=?,attempts=attempts+1,last_error=?,updated_at=NOW()
        WHERE account_id=? AND username=? AND active=true AND follows AND NOT followed_by
        AND status IN ('PENDING','REVIEW')""",outcome,msg,accountId,username);
    }
    db.update("UPDATE operations SET processed=processed+1,removed=removed+? WHERE id=?","REMOVED".equals(outcome)?1:0,operationId);
    event(accountId,operationId,username,outcome,msg);
  }
  @Transactional
  public void requestPause(long id) {
    Map<String,Object> op=operation(id);
    if("QUEUED".equals(op.get("status"))) finish(id,"PAUSED","Pausado antes de iniciar");
    else if("RUNNING".equals(op.get("status"))) db.update("UPDATE operations SET pause_requested=true,message='Pausa solicitada (aguardando item em processamento)' WHERE id=?",id);
  }
  @Transactional
  public void finish(long id,String state,String message) {
    Map<String,Object> op=operation(id);
    if(!Set.of("COMPLETED","PAUSED","FAILED").contains(state)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Estado inválido");
    if(!Set.of("RUNNING","QUEUED").contains(op.get("status"))) return;
    db.update("UPDATE operations SET status=?,message=?,finished_at=NOW() WHERE id=?",state,message,id);
    event(((Number)op.get("account_id")).longValue(),id,null,"OPERATION_"+state,message);
  }
  public void event(long accountId,Long operationId,String username,String action,String details) {
    db.update("INSERT INTO events(account_id,operation_id,username,action,details) VALUES (?,?,?,?,?)",accountId,operationId,username,action,details);
  }
  public List<Map<String,Object>> events(long accountId) {
    accountName(accountId);
    return db.query("SELECT username,action,details,occurred_at FROM events WHERE account_id=? ORDER BY id DESC LIMIT 40",this::map,accountId);
  }
}
