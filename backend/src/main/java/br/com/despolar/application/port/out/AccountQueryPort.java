package br.com.despolar.application.port.out;
import java.util.List;
import java.util.Map;
public interface AccountQueryPort {
  Map<String,Object> summary(long accountId);
  List<Map<String,Object>> profiles(long accountId,String status,String search,int page,int size);
}
