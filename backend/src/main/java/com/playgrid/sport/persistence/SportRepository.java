package com.playgrid.sport.persistence;

import com.playgrid.sport.domain.Sport;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SportRepository extends JpaRepository<Sport, UUID> {
    Optional<Sport> findByCode(String code);
}
