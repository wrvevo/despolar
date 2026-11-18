package br.com.despolar.application.legacy;
import br.com.despolar.adapter.out.persistence.Store;
import br.com.despolar.application.legacy.*;
import br.com.despolar.domain.PolarizationRules;


import java.time.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Regras conservadoras locais. Não são limites oficiais, não previnem penalidades
 * e não autorizam automação contrária aos termos da plataforma. */
@Service
public class SafetyService {
  private static final ZoneId ZONE=ZoneId.of("America/Sao_Paulo");
  private final JdbcTemplate db;
  private final Store store;
  public SafetyService(JdbcTemplate db,Store store){this.db=db;this.store=store;}

  private void ensure(long accountId){
    store.accountName(accountId);
    db.update("INSERT INTO safety_settings(account_id) VALUES (?) ON CONFLICT (account_id) DO NOTHING",accountId);
  }
  private Map<String,Object> settings(long accountId,boolean lock){
    ensure(accountId);
    return db.queryForMap("SELECT * FROM safety_settings WHERE account_id=?"+(lock?" FOR UPDATE":""),accountId);
  }
  private int number(Map<String,Object> s,String key){return ((Number)s.get(key)).intValue();}
  private Instant lastAttempt(long accountId){
    var rows=db.query("SELECT attempted_at FROM safety_attempts WHERE account_id=? ORDER BY attempted_at DESC LIMIT 1",
      (rs,n)->rs.getObject(1,OffsetDateTime.class).toInstant(),accountId);
    return rows.isEmpty()?null:rows.getFirst();
  }
  private int countAfter(long accountId,Instant when){
    return Objects.requireNonNull(db.queryForObject(
      "SELECT count(*) FROM safety_attempts WHERE account_id=? AND attempted_at>=?",Integer.class,
      accountId,OffsetDateTime.ofInstant(when,ZoneOffset.UTC)));
  }
  private Instant oldestWithin(long accountId,Instant since){
    var rows=db.query("SELECT attempted_at FROM safety_attempts WHERE account_id=? AND attempted_at>=? ORDER BY attempted_at LIMIT 1",
      (rs,n)->rs.getObject(1,OffsetDateTime.class).toInstant(),accountId,OffsetDateTime.ofInstant(since,ZoneOffset.UTC));
    return rows.isEmpty()?null:rows.getFirst();
  }
  private Map<String,Object> status(long accountId,Map<String,Object> s){
    Instant now=Instant.now();ZonedDateTime local=now.atZone(ZONE);
    int maxDay=number(s,"max_per_day"),maxHour=number(s,"max_per_hour");
    int gap=number(s,"min_gap_seconds");int start=number(s,"start_hour"),end=number(s,"end_hour");
    int daily=countAfter(accountId,now.minus(Duration.ofDays(1)));
    int hourly=countAfter(accountId,now.minus(Duration.ofHours(1)));
    Instant next=now;String reason="READY";
    if(local.getHour()<start||local.getHour()>=end){
      reason="OUTSIDE_HOURS";
      ZonedDateTime nextWindow=local.withHour(start).withMinute(0).withSecond(0).withNano(0);
      if(!local.isBefore(nextWindow))nextWindow=nextWindow.plusDays(1);
      next=nextWindow.toInstant();
    }
    Instant last=lastAttempt(accountId);
    if(last!=null&&now.isBefore(last.plusSeconds(gap))){
      reason="MIN_GAP";
      if(last.plusSeconds(gap).isAfter(next))next=last.plusSeconds(gap);
    }
    if(hourly>=maxHour){
      reason="HOURLY_LIMIT";
      Instant first=oldestWithin(accountId,now.minus(Duration.ofHours(1)));
      if(first!=null&&first.plus(Duration.ofHours(1)).isAfter(next))next=first.plus(Duration.ofHours(1));
    }
    if(daily>=maxDay){
      reason="DAILY_LIMIT";
      Instant first=oldestWithin(accountId,now.minus(Duration.ofDays(1)));
      if(first!=null&&first.plus(Duration.ofDays(1)).isAfter(next))next=first.plus(Duration.ofDays(1));
    }
    boolean held=s.get("hold_since")!=null;
    if(held)reason="SAFETY_HOLD";
    Map<String,Object> out=new LinkedHashMap<>();
    out.put("accountId",accountId);out.put("allowed",!held&& !next.isAfter(now));
    out.put("reason",reason);out.put("holdSince",s.get("hold_since"));out.put("holdReason",s.get("hold_reason"));
    out.put("maxPerDay",maxDay);out.put("maxPerHour",maxHour);out.put("minGapSeconds",gap);
    out.put("startHour",start);out.put("endHour",end);out.put("timezone",ZONE.toString());
    out.put("attemptsLast24h",daily);out.put("attemptsLastHour",hourly);
    out.put("nextEligibleAt",held?null:next.toString());
    out.put("lastAttemptAt",last==null?null:last.toString());
    return out;
  }
  public Map<String,Object> get(long accountId){return status(accountId,settings(accountId,false));}

  /** Inalterável durante operação ativa; tetos são *do aplicativo*, não do Instagram. */
  @Transactional
  public Map<String,Object> update(long accountId,Map<String,Integer> input){
    if(store.hasActiveOperation(accountId))throw new ResponseStatusException(HttpStatus.CONFLICT,"Pause a operação antes de ajustar as proteções");
    Map<String,Object> old=settings(accountId,true);
    int d=input.getOrDefault("maxPerDay",number(old,"max_per_day"));
    int h=input.getOrDefault("maxPerHour",number(old,"max_per_hour"));
    int g=input.getOrDefault("minGapSeconds",number(old,"min_gap_seconds"));
    int s=input.getOrDefault("startHour",number(old,"start_hour"));
    int e=input.getOrDefault("endHour",number(old,"end_hour"));
    if(d<1||d>20||h<1||h>5||g<300||g>3600||s<0||s>22||e<=s||e>24)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Limites aceitos: 1–20/dia; 1–5/hora; intervalo 300–3600 s; horários 0–24, início antes do fim");
    db.update("UPDATE safety_settings SET max_per_day=?,max_per_hour=?,min_gap_seconds=?,start_hour=?,end_hour=?,updated_at=NOW() WHERE account_id=?",
      d,h,g,s,e,accountId);
    store.event(accountId,null,null,"SAFETY_SETTINGS","Alteração de limites locais (não oficiais)");
    return get(accountId);
  }

  /** Grava a intenção *antes* do clique: falhas e processos interrompidos contam
   * para os limites. Bloqueio transacional impede ultrapassar cotas com dois agentes. */
  @Transactional
  public Map<String,Object> permit(long operationId,String username){
    Map<String,Object> op=store.operation(operationId);
    if(!"LIVE".equals(op.get("mode"))||!"RUNNING".equals(op.get("status")))
      throw new ResponseStatusException(HttpStatus.CONFLICT,"Operação real não está executando");
    long accountId=((Number)op.get("account_id")).longValue();
    Map<String,Object> policy=settings(accountId,true);
    Integer eligible=db.queryForObject("""
      SELECT count(*) FROM operation_items i JOIN profiles p
      ON p.account_id=? AND p.username=i.username
      WHERE i.operation_id=? AND i.username=? AND i.status='QUEUED'
      AND p.active AND p.follows AND NOT p.followed_by AND p.status IN ('PENDING','REVIEW')
      """,Integer.class,accountId,operationId,username);
    if(eligible==null||eligible!=1)
      throw new ResponseStatusException(HttpStatus.CONFLICT,"Item não elegível; não é permitido clicar");
    Integer existing=db.queryForObject("SELECT count(*) FROM safety_attempts WHERE operation_id=? AND username=?",Integer.class,operationId,username);
    if(existing!=null&&existing>0)return Map.of("allowed",false,"reason","ALREADY_ATTEMPTED","message","Tentativa já registrada; não repetir");
    Map<String,Object> result=status(accountId,policy);
    if(!Boolean.TRUE.equals(result.get("allowed")))return result;
    db.update("INSERT INTO safety_attempts(account_id,operation_id,username) VALUES (?,?,?)",accountId,operationId,username);
    store.event(accountId,operationId,username,"SAFETY_PERMIT","Tentativa de ação registrada antes do clique");
    Map<String,Object> permitted=new LinkedHashMap<>(status(accountId,policy));
    permitted.put("allowed",true);permitted.put("reason","PERMITTED");
    return permitted;
  }

  @Transactional
  public Map<String,Object> hold(long operationId,String reason){
    Map<String,Object> op=store.operation(operationId);
    long accountId=((Number)op.get("account_id")).longValue();
    Map<String,Object> policy=settings(accountId,true);
    String message=reason==null?"Falha de ação":reason.substring(0,Math.min(400,reason.length()));
    if(policy.get("hold_since")==null){
      db.update("UPDATE safety_settings SET hold_since=NOW(),hold_reason=?,updated_at=NOW() WHERE account_id=?",message,accountId);
      store.event(accountId,operationId,null,"SAFETY_HOLD",message);
    }
    return get(accountId);
  }

  /** Exige confirmação explícita após usuário verificar o Status da Conta. */
  @Transactional
  public Map<String,Object> acknowledge(long accountId,String confirmation){
    if(!"VERIFIQUEI_STATUS_DA_CONTA".equals(confirmation))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Revise o Status da Conta do Instagram antes de liberar");
    if(store.hasActiveOperation(accountId))throw new ResponseStatusException(HttpStatus.CONFLICT,"Pause/finalize a operação antes de liberar");
    settings(accountId,true);
    db.update("UPDATE safety_settings SET hold_since=NULL,hold_reason=NULL,updated_at=NOW() WHERE account_id=?",accountId);
    store.event(accountId,null,null,"SAFETY_RESUME","Retomada liberada manualmente após verificação declarada da conta");
    return get(accountId);
  }
}
