package br.com.despolar.application.legacy;
import br.com.despolar.adapter.out.persistence.Store;
import br.com.despolar.application.legacy.*;
import br.com.despolar.domain.PolarizationRules;


import java.util.*;
import java.net.URI;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Checagem MANUAL, não é motor automático de detecção de notícias falsas. */
@Service
public class FactCheckService {
  private final JdbcTemplate db;
  private final Store store;
  public FactCheckService(JdbcTemplate db, Store store){this.db=db;this.store=store;}
  private Map<String,Object> row(java.sql.ResultSet r,int n)throws java.sql.SQLException{
    var m=new LinkedHashMap<String,Object>();var meta=r.getMetaData();
    for(int i=1;i<=meta.getColumnCount();i++)m.put(meta.getColumnLabel(i),r.getObject(i));return m;
  }
  private static String str(Object x,int max){
    String s=x==null?"":String.valueOf(x).strip();
    if(s.length()>max)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Texto acima do limite de "+max+" caracteres");
    return s;
  }
  private static String url(Object x){
    String value=str(x,1200);if(value.isEmpty())return null;
    try { URI u=URI.create(value);if(!"https".equalsIgnoreCase(u.getScheme())||u.getHost()==null)
      throw new IllegalArgumentException("HTTPS obrigatório"); }
    catch(Exception ex){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Fonte deve ser URL HTTPS válida");}
    return value;
  }
  private static String verdict(Object x){
    String v=str(x,24);if(!Set.of("UNVERIFIED","DISPUTED","FALSE_VERIFIED","TRUE_VERIFIED","CORRECTED").contains(v))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Veredicto inválido");return v;
  }
  public List<Map<String,Object>> list(long accountId,String username){
    store.accountName(accountId);
    return db.query("""
      SELECT id,username,claim_text,content_type,content_url,evidence_url,verdict,note,reviewer,created_at,reviewed_at
      FROM fact_checks WHERE account_id=? AND username=? ORDER BY reviewed_at DESC,id DESC
      """,this::row,accountId,username);
  }
  public List<Map<String,Object>> flagged(long accountId){
    store.accountName(accountId);
    return db.query("""
      SELECT f.username, COUNT(*) AS evidence_count, MAX(f.reviewed_at) AS last_check
      FROM fact_checks f JOIN profiles p ON p.account_id=f.account_id AND p.username=f.username
      WHERE f.account_id=? AND p.active AND f.verdict='FALSE_VERIFIED'
      GROUP BY f.username ORDER BY evidence_count DESC, f.username
      """,this::row,accountId);
  }
  @Transactional
  public Map<String,Object> create(long accountId,String username,Map<String,Object> data){
    store.accountName(accountId);
    if(store.hasActiveOperation(accountId))throw new ResponseStatusException(HttpStatus.CONFLICT,"Aguarde concluir a operação");
    if(username==null||!username.matches("[a-z0-9._]{1,30}"))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Perfil inválido");
    Integer exists=db.queryForObject("SELECT COUNT(*) FROM profiles WHERE account_id=? AND username=? AND active",Integer.class,accountId,username);
    if(exists==null||exists==0)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Perfil não encontrado na exportação");
    String claim=str(data.get("claim"),1500),type=str(data.get("type"),12),result=verdict(data.get("verdict"));
    String contentUrl=url(data.get("contentUrl")),evidenceUrl=url(data.get("evidenceUrl")),note=str(data.get("note"),1500);
    if(claim.length()<10)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Descreva a afirmação factual (mínimo 10 caracteres)");
    if(!Set.of("POST","STORY","OTHER").contains(type))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Tipo inválido");
    // O rótulo mais forte exige pelo menos um link de checagem documental externo.
    if("FALSE_VERIFIED".equals(result)&&evidenceUrl==null)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Para sinalizar falsidade, indique uma fonte de checagem verificável");
    Long id=db.queryForObject("""
      INSERT INTO fact_checks(account_id,username,claim_text,content_type,content_url,evidence_url,verdict,note)
      VALUES (?,?,?,?,?,?,?,?) RETURNING id
      """,Long.class,accountId,username,claim,type,contentUrl,evidenceUrl,result,note);
    db.update("INSERT INTO fact_check_audit(fact_check_id,old_verdict,new_verdict,note) VALUES (?,NULL,?,?)",id,result,"Verificação manual registrada");
    store.event(accountId,null,username,"FACT_CHECK","Checagem manual #"+id+" : "+result);
    return Map.of("id",Objects.requireNonNull(id),"verdict",result);
  }
  @Transactional
  public Map<String,Object> correct(long accountId,long id,Map<String,Object> data){
    store.accountName(accountId);
    if(store.hasActiveOperation(accountId))throw new ResponseStatusException(HttpStatus.CONFLICT,"Aguarde concluir a operação");
    Map<String,Object> before=db.query("SELECT username,verdict,evidence_url FROM fact_checks WHERE account_id=? AND id=?",this::row,accountId,id)
      .stream().findFirst().orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Checagem não encontrada"));
    String result=verdict(data.get("verdict")),note=str(data.get("note"),1500),evidence=url(data.get("evidenceUrl"));
    if("FALSE_VERIFIED".equals(result)&&evidence==null&&before.get("evidence_url")==null)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Fonte necessária para sinalizar falsidade");
    db.update("UPDATE fact_checks SET verdict=?,note=?,evidence_url=COALESCE(?,evidence_url),reviewed_at=NOW() WHERE account_id=? AND id=?",result,note,evidence,accountId,id);
    db.update("INSERT INTO fact_check_audit(fact_check_id,old_verdict,new_verdict,note) VALUES (?,?,?,?)",id,before.get("verdict"),result,note);
    store.event(accountId,null,String.valueOf(before.get("username")),"FACT_CHECK_CORRECTION","Revisão manual #"+id+" : "+result);
    return Map.of("ok",true,"verdict",result);
  }
  public List<Map<String,Object>> audit(long accountId,long id){
    store.accountName(accountId);
    Integer exists=db.queryForObject("SELECT count(*) FROM fact_checks WHERE account_id=? AND id=?",Integer.class,accountId,id);
    if(exists==null||exists==0)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Checagem não encontrada");
    return db.query("SELECT old_verdict,new_verdict,changed_at,note FROM fact_check_audit WHERE fact_check_id=? ORDER BY changed_at DESC,id DESC",this::row,id);
  }
}
