package hk.pawfect.profile.persistence;

import hk.pawfect.profile.SitterProfile;
import hk.pawfect.profile.SitterProfileRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Repository
public class JpaSitterProfileRepository implements SitterProfileRepository {

    private final SitterProfileJpaRepository jpa;
    private final SitterProfileMapper mapper;

    public JpaSitterProfileRepository(SitterProfileJpaRepository jpa, SitterProfileMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override
    @Transactional
    public SitterProfile save(SitterProfile profile) {
        jpa.save(mapper.toEntity(profile));
        return profile;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<SitterProfile> findBySitterId(String sitterId) {
        return jpa.findById(sitterId).map(mapper::toDomain);
    }
}
