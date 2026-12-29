package com.playgrid.sport.persistence;

import com.playgrid.sport.domain.District;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DistrictRepository extends JpaRepository<District, UUID> {
    Optional<District> findByCode(String code);
}
