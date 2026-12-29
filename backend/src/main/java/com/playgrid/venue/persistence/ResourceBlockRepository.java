package com.playgrid.venue.persistence;

import com.playgrid.venue.domain.ResourceBlock;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ResourceBlockRepository extends JpaRepository<ResourceBlock, UUID> {
    List<ResourceBlock> findByResourceIdAndActiveTrueOrderByStartAtAsc(UUID resourceId);
}
