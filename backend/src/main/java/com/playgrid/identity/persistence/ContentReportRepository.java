package com.playgrid.identity.persistence;

import com.playgrid.identity.domain.ContentReport;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ContentReportRepository extends JpaRepository<ContentReport, UUID> {
    Page<ContentReport> findByStatusOrderByCreatedAtDesc(String status, Pageable pageable);
    Page<ContentReport> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
