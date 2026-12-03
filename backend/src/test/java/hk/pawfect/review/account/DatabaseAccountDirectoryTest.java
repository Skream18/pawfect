package hk.pawfect.review.account;
import hk.pawfect.review.persistence.DirectoryAccountEntity;
import hk.pawfect.review.persistence.DirectoryAccountRepository;
import hk.pawfect.review.api.ReviewProblem;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import java.util.Optional;
@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:account-directory;MODE=PostgreSQL;DB_CLOSE_DELAY=-1"})
@ActiveProfiles("test") @Transactional
class DatabaseAccountDirectoryTest {
 @Autowired AccountDirectory directory; @Autowired JdbcTemplate jdbc;
 @Test void readsStoredNamesRolesAndEmail() {
  jdbc.update("insert into pf_directory_accounts(id,name,role,email) values(?,?,?,?)","stored","Stored Name","SITTER","sitter@example.test");
  var a=directory.find("stored");assertThat(a.name()).isEqualTo("Stored Name");assertThat(a.role()).isEqualTo("SITTER");assertThat(a.email()).isEqualTo("sitter@example.test");
 }
 @Test void unknownAccountIsRejected() {assertThatThrownBy(() -> directory.find("missing")).isInstanceOf(ReviewProblem.class);}
 @Test void missingEmailRemainsMissingAndDirectoryIsOrdered() {
  jdbc.update("insert into pf_directory_accounts(id,name,role) values('z','Zed','OWNER'),('a','Amy','SITTER')");
  assertThat(directory.all()).extracting(AccountDirectory.Entry::id).containsExactly("a","z");assertThat(directory.find("a").email()).isEmpty();
 }
 @Test void lookupUsesOneRepositoryQuery() {
  var repository=mock(DirectoryAccountRepository.class);var row=new DirectoryAccountEntity();row.id="stored";row.name="Stored Name";row.role="OWNER";
  when(repository.findById("stored")).thenReturn(Optional.of(row));assertEquals("Stored Name",new DatabaseAccountDirectory(repository).find("stored").name());
  verify(repository).findById("stored");verifyNoMoreInteractions(repository);
 }
 @Test void severalAccountsAreLookedUpInOneQuery() {
  var repository=mock(DirectoryAccountRepository.class);
  var a=new DirectoryAccountEntity();a.id="a";a.name="Amy";a.role="SITTER";var b=new DirectoryAccountEntity();b.id="b";b.name="Ben";b.role="OWNER";
  when(repository.findAllByIdIn(any())).thenReturn(java.util.List.of(b,a));
  var found=new DatabaseAccountDirectory(repository).find(java.util.List.of("a","b","a"));
  assertThat(found.keySet()).containsExactly("a","b");assertEquals("Ben",found.get("b").name());
  verify(repository).findAllByIdIn(any());verifyNoMoreInteractions(repository);
 }
 @Test void aBatchWithAnUnknownAccountIsRejectedAndAnEmptyBatchAsksNothing() {
  var repository=mock(DirectoryAccountRepository.class);var a=new DirectoryAccountEntity();a.id="a";a.name="Amy";a.role="SITTER";
  when(repository.findAllByIdIn(any())).thenReturn(java.util.List.of(a));
  var directory=new DatabaseAccountDirectory(repository);
  assertThatThrownBy(() -> directory.find(java.util.List.of("a","ghost"))).isInstanceOf(ReviewProblem.class);
  assertThat(directory.find(java.util.List.<String>of())).isEmpty();
  verify(repository,times(1)).findAllByIdIn(any());
 }
 @Test void theDefaultBatchLookupFallsBackToOneLookupEach() {
  AccountDirectory plain=new AccountDirectory(){
   @Override public java.util.List<Entry> all(){return java.util.List.of(new Entry("a","Amy","SITTER",""),new Entry("b","Ben","OWNER",""));}
  };
  assertThat(plain.find(java.util.List.of("b","a","b")).keySet()).containsExactly("b","a");
 }
}
