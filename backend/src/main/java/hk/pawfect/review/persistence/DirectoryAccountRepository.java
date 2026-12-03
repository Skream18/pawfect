package hk.pawfect.review.persistence;
import java.util.*;
public interface DirectoryAccountRepository extends org.springframework.data.repository.Repository<DirectoryAccountEntity,String> {
 Optional<DirectoryAccountEntity> findById(String id);
 List<DirectoryAccountEntity> findAllByOrderByNameAscIdAsc();
 List<DirectoryAccountEntity> findAllByIdIn(Collection<String> ids);
}
