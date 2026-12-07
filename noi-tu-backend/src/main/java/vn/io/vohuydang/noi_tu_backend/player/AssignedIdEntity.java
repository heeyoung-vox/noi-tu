package vn.io.vohuydang.noi_tu_backend.player;

import org.springframework.data.domain.Persistable;

import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Transient;

/**
 * For entities whose id is set in Java before saving. Spring Data's {@code save()} treats an entity with an id
 * as already saved and merges it (a SELECT, then an INSERT). This flag tells it the entity is new, so it inserts directly.
 */
@MappedSuperclass
public abstract class AssignedIdEntity<ID> implements Persistable<ID> {

    @Transient
    private boolean isNew = true;

    @Override
    public boolean isNew() {
        return isNew;
    }

    @PostPersist
    @PostLoad
    void markSaved() {
        isNew = false;
    }
}
