package hk.pawfect.review.account;
import hk.pawfect.review.persistence.DirectoryAccountEntity;
import hk.pawfect.review.persistence.DirectoryAccountRepository;
import hk.pawfect.review.api.ReviewProblem;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
/** Identity and recipient data come only from Postgres, never in-code seeds or environment fallbacks. */
@Component @Transactional(readOnly=true)
public class DatabaseAccountDirectory implements AccountDirectory {
 private final DirectoryAccountRepository accounts;
 public DatabaseAccountDirectory(DirectoryAccountRepository accounts) {this.accounts=accounts;}
 @Override public Entry find(String id) {return entry(accounts.findById(id).orElseThrow(() -> ReviewProblem.missing("Account not found.")));}
 @Override public Map<String,Entry> find(Collection<String> ids) {
  var wanted=new LinkedHashSet<>(ids);var byId=new LinkedHashMap<String,Entry>();
  if(!wanted.isEmpty())for(var a:accounts.findAllByIdIn(wanted))byId.put(a.id,entry(a));
  var found=new LinkedHashMap<String,Entry>();
  for(String id:wanted){var e=byId.get(id);if(e==null)throw ReviewProblem.missing("Account not found.");found.put(id,e);}
  return found;}
 @Override public List<Entry> all() {return accounts.findAllByOrderByNameAscIdAsc().stream().map(this::entry).toList();}
 private Entry entry(DirectoryAccountEntity a) {return new Entry(a.id,a.name,a.role,a.email==null ? "" : a.email);}
}
