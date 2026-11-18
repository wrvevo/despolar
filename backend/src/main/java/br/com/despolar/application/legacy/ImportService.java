package br.com.despolar.application.legacy;
import br.com.despolar.adapter.out.persistence.Store;
import br.com.despolar.application.legacy.*;
import br.com.despolar.domain.PolarizationRules;


import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import java.io.*;
import java.util.*;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

@Service
public class ImportService {
  private static final Pattern USERNAME=Pattern.compile("[a-z0-9._]{1,30}");
  private static final int MAX_JSON=12_000_000;
  private final ObjectMapper mapper;
  private final Store store;
  public ImportService(ObjectMapper mapper,Store store) {this.mapper=mapper;this.store=store;}
  public static String normalized(String s) {
    String value=s==null?"":s.strip().replace("@","").toLowerCase(Locale.ROOT);
    if(!USERNAME.matcher(value).matches()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Nome de usuário inválido: "+value);
    return value;
  }
  public Map<String,Object> load(String account,MultipartFile zip) throws IOException {
    String accountUsername=normalized(account);
    if(zip.isEmpty()||zip.getSize()>25_000_000L) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"O ZIP deve ter até 25 MB");
    Set<String> followers=new HashSet<>(),following=new HashSet<>();
    int followersFiles=0, followingFiles=0;
    try(ZipInputStream stream=new ZipInputStream(zip.getInputStream())) {
      for(ZipEntry entry;(entry=stream.getNextEntry())!=null;) {
        if(entry.isDirectory())continue;
        String path=entry.getName().replace('\\','/');
        String filename=path.substring(path.lastIndexOf('/')+1).toLowerCase(Locale.ROOT);
        boolean followerFile=filename.matches("followers(?:_\\d+)?\\.json");
        boolean followingFile=filename.equals("following.json");
        if(!path.contains("followers_and_following/")||(!followerFile&&!followingFile))continue;
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        byte[] buffer=new byte[8192];int n;
        while((n=stream.read(buffer))!=-1) {
          if(bytes.size()+n>MAX_JSON) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"JSON de relacionamentos excede 12 MB");
          bytes.write(buffer,0,n);
        }
        JsonNode root=mapper.readTree(bytes.toByteArray());
        if(followerFile) { followersFiles++;parseFollowers(root,followers); }
        else {followingFiles++;parseFollowing(root,following);}
      }
    } catch(IllegalArgumentException e) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"ZIP ou JSON inválido: "+e.getMessage());
    }
    if(followersFiles==0||followingFiles==0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"ZIP precisa conter followers_1.json e following.json em connections/followers_and_following/");
    Set<String> all=new TreeSet<>(followers);all.addAll(following);
    List<Store.Relation> relations=new ArrayList<>();
    for(String name:all) relations.add(new Store.Relation(name,following.contains(name),followers.contains(name)));
    long id=store.account(accountUsername);
    store.importRelations(id,relations,zip.getOriginalFilename()==null?"export.zip":zip.getOriginalFilename(),followers.size(),following.size());
    return Map.of("accountId",id,"followers",followers.size(),"following",following.size(),"nonreciprocal",following.stream().filter(n->!followers.contains(n)).count(),"mutual",following.stream().filter(followers::contains).count());
  }
  public Map<String,Object> legacy(long accountId,MultipartFile file) throws IOException {
    if(file.isEmpty()||file.getSize()>5_000_000L) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Arquivo de progresso deve ter até 5 MB");
    JsonNode root=mapper.readTree(file.getInputStream());
    JsonNode states=root.path("states");
    if(!states.isObject()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"JSON legado sem campo states");
    Map<String,String> normalized=new HashMap<>();
    states.fields().forEachRemaining(entry->{
      String name=entry.getKey().trim().toLowerCase(Locale.ROOT);
      if(USERNAME.matcher(name).matches()) normalized.put(name,entry.getValue().asText(""));
    });
    int updated=store.importLegacy(accountId,normalized);
    return Map.of("updated",updated,"export",root.path("export").asText("desconhecido"));
  }
  private void parseFollowers(JsonNode node,Set<String> dest) {
    if(!node.isArray()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"followers_1.json precisa conter uma lista");
    for(JsonNode row:node) {
      JsonNode data=row.path("string_list_data");
      if(data.isArray()) for(JsonNode item:data) add(dest,item.path("value").asText(""));
    }
  }
  private void parseFollowing(JsonNode node,Set<String> dest) {
    JsonNode data=node.path("relationships_following");
    if(!data.isArray()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"following.json sem relationships_following");
    for(JsonNode item:data) {
      String name=item.path("title").asText("");
      if(name.isBlank()) {
        JsonNode entries=item.path("string_list_data");
        if(entries.isArray()&&entries.size()>0) name=entries.get(0).path("value").asText("");
      }
      add(dest,name);
    }
  }
  private void add(Set<String> dest,String username) {
    if(username==null)return;
    String n=username.strip().toLowerCase(Locale.ROOT);
    if(USERNAME.matcher(n).matches()) dest.add(n);
  }
}
