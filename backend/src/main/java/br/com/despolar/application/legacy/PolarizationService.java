package br.com.despolar.application.legacy;
import br.com.despolar.adapter.out.persistence.Store;
import br.com.despolar.application.legacy.*;
import br.com.despolar.domain.PolarizationRules;


import java.util.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PolarizationService {
  private final JdbcTemplate db;
  private final Store store;
  public PolarizationService(JdbcTemplate db,Store store){this.db=db;this.store=store;}
  private Map<String,Object> map(java.sql.ResultSet rs,int n)throws java.sql.SQLException{
    var out=new LinkedHashMap<String,Object>();var md=rs.getMetaData();
    for(int i=1;i<=md.getColumnCount();i++)out.put(md.getColumnLabel(i),rs.getObject(i));return out;
  }
  public List<Map<String,Object>> list(long accountId,int minimum){
    store.accountName(accountId);
    if(minimum<0||minimum>100)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Limite deve estar entre 0 e 100");
    return db.query("""
      SELECT a.username,a.score,a.sample_count,a.political_count,a.confidence,a.signals,a.approved_for_review,a.analyzed_at,
             p.status,p.follows,p.followed_by,a.story_count,a.post_count,a.story_score,a.post_score,
             (SELECT COUNT(*) FROM content_assessment_history h
               WHERE h.account_id=a.account_id AND h.username=a.username) AS history_count,
             (SELECT h.score FROM content_assessment_history h
               WHERE h.account_id=a.account_id AND h.username=a.username
               ORDER BY h.recorded_at DESC,h.id DESC OFFSET 1 LIMIT 1) AS previous_score
      FROM content_assessments a JOIN profiles p ON p.account_id=a.account_id AND p.username=a.username
      WHERE a.account_id=? AND p.active AND a.score>=? ORDER BY a.score DESC,a.username
      """,this::map,accountId,minimum);
  }
  @Transactional
  public Map<String,Object> analyze(long accountId,String username,List<String> posts){
    return analyzeMixed(accountId,username,posts,List.of());
  }
  /** O OCR é somente uma ajuda de entrada; usuário revisa o texto antes de salvar. */
  @Transactional
  public Map<String,Object> analyzeMixed(long accountId,String username,List<String> posts,List<String> stories){
    store.accountName(accountId);
    if(store.hasActiveOperation(accountId))throw new ResponseStatusException(HttpStatus.CONFLICT,"Finalize a operação antes de reanalisar");
    if(username==null||!username.matches("[a-z0-9._]{1,30}"))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Usuário inválido");
    Integer n=db.queryForObject("SELECT COUNT(*) FROM profiles WHERE account_id=? AND username=? AND active",Integer.class,accountId,username);
    if(n==null||n==0)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Perfil não localizado na exportação");
    if(posts==null||stories==null||posts.size()+stories.size()<1||posts.size()+stories.size()>20)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Informe de 1 a 20 textos entre postagens e Stories");
    // pontuações por formato para não ocultar a diferença entre feed e Stories.
    PolarizationRules.Assessment all,postResult=null,storyResult=null;
    try {
      var texts=new ArrayList<String>(posts);texts.addAll(stories);
      all=PolarizationRules.assess(texts);
      if(!posts.isEmpty())postResult=PolarizationRules.assess(posts);
      if(!stories.isEmpty())storyResult=PolarizationRules.assess(stories);
    }catch(IllegalArgumentException ex){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,ex.getMessage());}
    int storyScore=storyResult==null?0:storyResult.score();
    int postScore=postResult==null?0:postResult.score();
    // Sem peso artificial para a mídia: média simples de todas as amostras, mesmo método da v3.
    int score=all.score();
    String signals=String.join("; ",all.signals());
    var fingerprintInputs=new ArrayList<String>();
    posts.forEach(x->fingerprintInputs.add("POST:"+x));
    stories.forEach(x->fingerprintInputs.add("STORY:"+x));
    String fingerprint=fingerprint(fingerprintInputs);
    db.update("""
      INSERT INTO content_assessment_history
      (account_id,username,score,sample_count,political_count,confidence,signals,sample_fingerprint,method_version,source,
       story_count,post_count,story_score,post_score,source_details)
      VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)""",
      accountId,username,score,all.sampleCount(),all.politicalPosts(),all.confidence(),signals,fingerprint,
      "heuristic-v0.2",stories.isEmpty()?"MANUAL":"MIXED",stories.size(),posts.size(),
      storyResult==null?null:storyScore,postResult==null?null:postScore,
      stories.isEmpty()?"POST_TEXT":posts.isEmpty()?"STORY_TEXT":"POST_AND_STORY");
    // Uma nova reanálise revoga aprovações de fila anteriores.
    db.update("""
      INSERT INTO content_assessments
      (account_id,username,score,sample_count,political_count,confidence,signals,approved_for_review,story_count,post_count,story_score,post_score)
      VALUES(?,?,?,?,?,?,?,FALSE,?,?,?,?)
      ON CONFLICT(account_id,username) DO UPDATE SET score=EXCLUDED.score,
      sample_count=EXCLUDED.sample_count,political_count=EXCLUDED.political_count,confidence=EXCLUDED.confidence,
      signals=EXCLUDED.signals,approved_for_review=FALSE,story_count=EXCLUDED.story_count,
      post_count=EXCLUDED.post_count,story_score=EXCLUDED.story_score,post_score=EXCLUDED.post_score,analyzed_at=NOW()""",
      accountId,username,score,all.sampleCount(),all.politicalPosts(),all.confidence(),signals,stories.size(),posts.size(),
      storyResult==null?null:storyScore,postResult==null?null:postScore);
    store.event(accountId,null,username,"CONTENT_SCORE","Índice de linguagem política confrontativa: "+score+
      " ("+posts.size()+" posts; "+stories.size()+" Stories)");
    var response=new LinkedHashMap<String,Object>();
    response.put("username",username);response.put("score",score);response.put("confidence",all.confidence());
    response.put("signals",all.signals());response.put("sampleCount",all.sampleCount());
    response.put("politicalPosts",all.politicalPosts());response.put("method",all.method());
    response.put("perPostScores",all.perPostScores());response.put("storyCount",stories.size());
    response.put("postCount",posts.size());response.put("storyScore",storyResult==null?null:storyScore);
    response.put("postScore",postResult==null?null:postScore);
    return response;
  }
  // Hash somente para identificar uma amostra repetida; os textos não são persistidos.
  private static String fingerprint(List<String> posts) {
    try {
      MessageDigest digest=MessageDigest.getInstance("SHA-256");
      // Delimitadores com comprimento evitam colisões por concatenação de textos distintos.
      var items=posts.stream().map(x->x.strip().replaceAll("\\s+"," ").toLowerCase(Locale.ROOT)).sorted().toList();
      for(String item:items){
        byte[] bytes=item.getBytes(StandardCharsets.UTF_8);
        digest.update(java.nio.ByteBuffer.allocate(4).putInt(bytes.length).array());digest.update(bytes);
      }
      return HexFormat.of().formatHex(digest.digest());
    }catch(NoSuchAlgorithmException e){throw new IllegalStateException("SHA-256 indisponível",e);}
  }
  public Map<String,Object> history(long accountId,String username,int limit){
    store.accountName(accountId);
    if(username==null||!username.matches("[a-z0-9._]{1,30}"))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Usuário inválido");
    Integer exists=db.queryForObject("SELECT COUNT(*) FROM profiles WHERE account_id=? AND username=?",Integer.class,accountId,username);
    if(exists==null||exists==0)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Perfil não encontrado");
    int take=Math.max(1,Math.min(200,limit));
    List<Map<String,Object>> records=db.query("""
      SELECT id,score,sample_count,political_count,confidence,signals,method_version,source,recorded_at,
             sample_fingerprint,story_count,post_count,story_score,post_score,source_details
      FROM content_assessment_history WHERE account_id=? AND username=?
      ORDER BY recorded_at DESC,id DESC LIMIT ?""",this::map,accountId,username,take);
    Map<String,Object> response=new LinkedHashMap<>();
    response.put("username",username);
    // Não retornamos o fingerprint, somente o indicador de amostra repetida.
    if(records.isEmpty()){
      response.put("entries",List.of());response.put("total",0);response.put("delta",null);
      response.put("trend","NO_DATA");response.put("sameSample",false);
      return response;
    }
    Map<String,Object> latest=records.get(0);
    Map<String,Object> previous=records.size()>1?records.get(1):null;
    boolean same=previous!=null&&latest.get("sample_fingerprint")!=null&&
      latest.get("sample_fingerprint").equals(previous.get("sample_fingerprint"));
    Integer delta=previous==null?null:((Number)latest.get("score")).intValue()-((Number)previous.get("score")).intValue();
    String trend=delta==null?"NO_BASELINE":same?"SAME_SAMPLE":delta>0?"UP":delta<0?"DOWN":"STABLE";
    var publicEntries=new ArrayList<Map<String,Object>>();
    for(var record:records){var clean=new LinkedHashMap<String,Object>(record);clean.remove("sample_fingerprint");publicEntries.add(clean);}
    response.put("entries",publicEntries);response.put("total",db.queryForObject(
      "SELECT COUNT(*) FROM content_assessment_history WHERE account_id=? AND username=?",Integer.class,accountId,username));
    response.put("delta",delta);response.put("trend",trend);response.put("sameSample",same);
    response.put("currentScore",latest.get("score"));response.put("previousScore",previous==null?null:previous.get("score"));
    response.put("note","Histórico de linguagem usada em posts e Stories fornecidos voluntariamente. Variações da amostra e do volume de Stories afetam a pontuação. Não caracteriza a ideologia ou a personalidade de ninguém.");
    return response;
  }
  @Transactional
  public Map<String,Object> approve(long accountId,String username,boolean approved){
    store.accountName(accountId);
    if(store.hasActiveOperation(accountId))throw new ResponseStatusException(HttpStatus.CONFLICT,"Finalize a operação antes de modificar aprovações");
    int count=db.update("""
      UPDATE content_assessments SET approved_for_review=? WHERE account_id=? AND username=?
      AND sample_count>=3 AND EXISTS(SELECT 1 FROM profiles p WHERE p.account_id=? AND p.username=?
      AND p.active AND p.follows AND NOT p.followed_by AND p.status IN ('PENDING','REVIEW'))""",
      approved,accountId,username,accountId,username);
    if(count!=1)throw new ResponseStatusException(HttpStatus.CONFLICT,"Perfil não elegível ou amostra insuficiente (mínimo: 3 textos)");
    store.event(accountId,null,username,"CONTENT_REVIEW",approved?"Aprovado manualmente para filtro de conteúdo":"Aprovação retirada");
    return Map.of("ok",true,"approved",approved);
  }
}
