package com.playgrid.booking.persistence;

import com.playgrid.booking.domain.Booking;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookingRepository extends JpaRepository<Booking, UUID> {
    Optional<Booking> findByBookedByUserIdAndIdempotencyKey(UUID bookedByUserId, String idempotencyKey);
    List<Booking> findByBookedByUserIdOrderByStartAtDesc(UUID userId);
    List<Booking> findByVenueIdOrderByStartAtDesc(UUID venueId);

    @Query("SELECT b FROM Booking b WHERE b.bookingStatus = 'HOLD' AND b.holdExpiresAt <= :now")
    List<Booking> findExpiredHolds(@Param("now") Instant now);
}
