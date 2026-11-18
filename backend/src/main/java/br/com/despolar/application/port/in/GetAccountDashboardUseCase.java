package br.com.despolar.application.port.in;
import java.util.Map;
import java.util.List;
public interface GetAccountDashboardUseCase {
  Map<String,Object> summary(long id);
  List<Map<String,Object>> profiles(long id,String status,String search,int page,int size);
}
