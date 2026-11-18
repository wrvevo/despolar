package br.com.despolar.adapter.out.persistence;

import br.com.despolar.application.port.out.MonitorRepositoryPort;
import br.com.despolar.application.port.out.MonitorScoringPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import java.time.Instant;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.*;

/** Persistência somente de métricas e fingerprints HMAC, nunca o conteúdo original. */
@Repository
public class JdbcMonitorAdapter implements MonitorRepositoryPort {
 private final JdbcTemplate db;
 public JdbcMonitorAdapter(JdbcTemplate db){this.db=db;}
 private Map<String,Object> row(ResultSet rs,int n)throws SQLException {
   Map<String,Object> o=new LinkedHashMap<>();var md=rs.getMetaData();
   for(int i=1;i<=md.getColumnCount();i++)o.put(md.getColumnLabel(i),rs.getObject(i));return o;
 }
 @Override public boolean importedActiveProfile(long id,String username){
  Integer n=db.queryForObject("SELECT COUNT(*) FROM profiles WHERE account_id=? AND username=? AND active=true AND follows=true",Integer.class,id,username);
  return n!=null&&n>0;
 }
 @Override public boolean addEvidence(long id,String username,String kind,String fingerprint,MonitorScoringPort.Score score){
  int n=db.update("""
    INSERT INTO monitor_evidence(account_id,username,kind,fingerprint,score,political_topics,signal_count,method,created_at)
    VALUES (?,?,?,?,?,?,?,?,NOW()) ON CONFLICT(account_id,username,fingerprint) DO NOTHING
    """,id,username,kind,fingerprint,score.value(),score.politicalTopics(),score.signalCount(),score.method());
  return n>0;
 }
 @Override public List<Long> enabledAccounts(){return db.queryForList("SELECT account_id FROM monitor_settings WHERE enabled=true",Long.class);}
 @Override public boolean monitoringEnabled(long id){
  Boolean enabled=db.query("SELECT enabled FROM monitor_settings WHERE account_id=?",rs->rs.next()?rs.getBoolean(1):false,id);
  return Boolean.TRUE.equals(enabled);
 }
 @Override public void configure(long id,boolean enabled){
  if(db.queryForObject("SELECT COUNT(*) FROM accounts WHERE id=?",Integer.class,id)==0)throw new IllegalArgumentException("Conta não encontrada");
  db.update("INSERT INTO monitor_settings(account_id,enabled) VALUES (?,?) ON CONFLICT(account_id) DO UPDATE SET enabled=EXCLUDED.enabled,updated_at=NOW()",id,enabled);
 }
 @Override public long createRun(long id,Instant bucket,Instant start,Instant since){
  List<Long> rows=db.query("""
    INSERT INTO monitor_runs(account_id,bucket_at,started_at,window_from,status)
    VALUES (?,?,?,?,'RUNNING') ON CONFLICT(account_id,bucket_at) DO NOTHING RETURNING id
    """,(rs,n)->rs.getLong(1),id,java.sql.Timestamp.from(bucket),java.sql.Timestamp.from(start),java.sql.Timestamp.from(since));
  return rows.isEmpty()?0:rows.getFirst();
 }
 @Override public int snapshot(long runId,long id,Instant since,Instant until){
  // Uma linha por conta seguida importada. 'Dados insuficientes' não recebe score numérico.
  return db.update("""
    INSERT INTO monitor_snapshots(run_id,account_id,username,score,sample_count,post_count,story_count,coverage,trend,
                                  delta,verified_false_claims,created_at)
    SELECT ?, p.account_id,p.username,
      CASE WHEN COALESCE(recent.samples,0)>0 THEN recent.avgscore ELSE NULL END,
      COALESCE(recent.samples,0),COALESCE(recent.posts,0),COALESCE(recent.stories,0),
      CASE WHEN COALESCE(recent.samples,0)>=3 THEN 'ASSESSED'
           WHEN COALESCE(recent.samples,0)>0 THEN 'LOW_SAMPLE'
           WHEN EXISTS(SELECT 1 FROM monitor_evidence old WHERE old.account_id=p.account_id AND old.username=p.username)
             THEN 'NO_NEW_EVIDENCE' ELSE 'NO_AUTHORIZED_SOURCE' END,
      CASE WHEN COALESCE(recent.samples,0)<3 OR previous.score IS NULL THEN 'NO_COMPARISON'
           WHEN recent.avgscore-previous.score>=5 THEN 'UP'
           WHEN recent.avgscore-previous.score<=-5 THEN 'DOWN' ELSE 'STABLE' END,
      CASE WHEN COALESCE(recent.samples,0)>=3 AND previous.score IS NOT NULL THEN recent.avgscore-previous.score ELSE NULL END,
      (SELECT count(*) FROM fact_checks fc WHERE fc.account_id=p.account_id AND fc.username=p.username AND fc.verdict='FALSE_VERIFIED'),
      NOW()
    FROM profiles p
    LEFT JOIN LATERAL (
      SELECT count(*)::int samples,round(avg(e.score))::int avgscore,
             count(*) FILTER(WHERE e.kind='POST')::int posts,
             count(*) FILTER(WHERE e.kind='STORY')::int stories
      FROM monitor_evidence e
      WHERE e.account_id=p.account_id AND e.username=p.username AND e.created_at>? AND e.created_at<=?
    ) recent ON true
    LEFT JOIN LATERAL (
      SELECT ms.score FROM monitor_snapshots ms JOIN monitor_runs mr ON mr.id=ms.run_id
      WHERE ms.account_id=p.account_id AND ms.username=p.username AND ms.coverage='ASSESSED'
        AND mr.id<>? ORDER BY ms.id DESC LIMIT 1
    ) previous ON true
    WHERE p.account_id=? AND p.active=true AND p.follows=true
    """,runId,java.sql.Timestamp.from(since),java.sql.Timestamp.from(until),runId,id);
 }
 @Override public void finish(long id,int count){db.update("UPDATE monitor_runs SET status='COMPLETED',finished_at=NOW(),profiles_scanned=? WHERE id=?",count,id);}
 @Override public List<Map<String,Object>> runs(long id,int limit){
  return db.query("SELECT id,bucket_at,started_at,finished_at,window_from,status,profiles_scanned FROM monitor_runs WHERE account_id=? ORDER BY bucket_at DESC LIMIT ?",this::row,id,limit);
 }
 @Override public List<Map<String,Object>> profileHistory(long id,String username,int limit){
  return db.query("""
    SELECT s.id,r.bucket_at,s.score,s.sample_count,s.post_count,s.story_count,
      s.coverage,s.trend,s.delta,s.verified_false_claims
    FROM monitor_snapshots s JOIN monitor_runs r ON r.id=s.run_id
    WHERE s.account_id=? AND s.username=? ORDER BY r.bucket_at DESC LIMIT ?
    """,this::row,id,username,limit);
 }
 @Override public Map<String,Object> settings(long id){
   List<Map<String,Object>> rows=db.query("SELECT account_id,enabled,updated_at FROM monitor_settings WHERE account_id=?",this::row,id);
   if(rows.isEmpty())return Map.of("accountId",id,"enabled",false,"everyHours",4);
   Map<String,Object> result=new LinkedHashMap<>(rows.getFirst());result.put("everyHours",4);return result;
 }
}
