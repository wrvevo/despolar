package br.com.despolar.adapter.in.scheduler;
import br.com.despolar.application.port.in.MonitorUseCase;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Agendamento via Spring; criacao de ciclo idempotente no Postgres para replicas. */
@Component
@EnableScheduling
public class FourHourMonitorScheduler {
  private final MonitorUseCase monitor;
  public FourHourMonitorScheduler(MonitorUseCase monitor){this.monitor=monitor;}
  @Scheduled(cron="${despolar.monitor.cron:0 0 */4 * * *}",zone="${despolar.monitor.timezone:UTC}")
  public void scheduled(){monitor.runAllDueAccounts();}
}
