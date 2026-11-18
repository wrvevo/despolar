package br.com.despolar.domain.monitor;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

/** Regras sem dependencias de infraestrutura: conteudo observado != crenca do autor. */
public final class MonitoringPolicy {
  private MonitoringPolicy() {}
  public static final int INTERVAL_HOURS=4;
  public static Instant bucketStart(Instant at) {
    long seconds=INTERVAL_HOURS * 3600L;
    return Instant.ofEpochSecond(Math.floorDiv(at.getEpochSecond(),seconds)*seconds);
  }
  public static String coverage(int freshSamples, boolean hasOldEvidence) {
    if(freshSamples>=3)return "ASSESSED";
    if(freshSamples>0)return "LOW_SAMPLE";
    return hasOldEvidence?"NO_NEW_EVIDENCE":"NO_AUTHORIZED_SOURCE";
  }
  public static String trend(Integer previous,Integer current) {
    if(current==null||previous==null)return "NO_COMPARISON";
    int delta=current-previous;
    return delta>=5?"UP":delta<=-5?"DOWN":"STABLE";
  }
  public static boolean actionable(String status) {return "ASSESSED".equals(status);}
}
