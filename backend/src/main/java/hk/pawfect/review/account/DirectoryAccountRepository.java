package hk.pawfect.review.account;
import java.util.*;
public interface DirectoryAccountRepository extends org.springframework.data.repository.Repository<DirectoryAccountEntity,String> {
 Optional<DirectoryAccountEntity> findById(String id);
 List<DirectoryAccountEntity> findAllByOrderByNameAscIdAsc();
}
