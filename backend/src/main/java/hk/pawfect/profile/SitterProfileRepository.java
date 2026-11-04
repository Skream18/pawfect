package hk.pawfect.profile;

import java.util.Optional;

public interface SitterProfileRepository {

    SitterProfile save(SitterProfile profile);

    Optional<SitterProfile> findBySitterId(String sitterId);
}
