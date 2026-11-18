package br.com.despolar.adapter.out.persistence;
import br.com.despolar.application.port.out.AccountQueryPort;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
@Component
public class JdbcAccountQueryAdapter implements AccountQueryPort {
  private final Store store;
  public JdbcAccountQueryAdapter(Store store){this.store=store;}
  @Override public Map<String,Object> summary(long id){return store.summary(id);}
  @Override public List<Map<String,Object>> profiles(long id,String status,String search,int page,int size){
    return store.profiles(id,status,search,page,size);
  }
}
