package com.playgrid.sport.persistence;

import com.playgrid.sport.domain.SportFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SportFormatRepository extends JpaRepository<SportFormat, UUID> {
    Optional<SportFormat> findByCode(String code);
    List<SportFormat> findBySportId(UUID sportId);
}
