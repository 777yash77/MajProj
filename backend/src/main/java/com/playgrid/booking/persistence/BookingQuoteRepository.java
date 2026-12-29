package com.playgrid.booking.persistence;

import com.playgrid.booking.domain.BookingQuote;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BookingQuoteRepository extends JpaRepository<BookingQuote, UUID> {}
