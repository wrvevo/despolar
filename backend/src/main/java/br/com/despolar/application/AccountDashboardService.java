package br.com.despolar.application;
import br.com.despolar.application.port.in.GetAccountDashboardUseCase;
import br.com.despolar.application.port.out.AccountQueryPort;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
@Service
public class AccountDashboardService implements GetAccountDashboardUseCase {
  private final AccountQueryPort repository;
  public AccountDashboardService(AccountQueryPort repository){this.repository=repository;}
  @Override public Map<String,Object> summary(long id){return repository.summary(id);}
  @Override public List<Map<String,Object>> profiles(long id,String status,String search,int page,int size){
    return repository.profiles(id,status,search,Math.max(0,page),Math.min(200,Math.max(1,size)));
  }
}
