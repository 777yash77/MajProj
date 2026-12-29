package com.playgrid.booking.api;

import com.playgrid.booking.application.BookingService;
import com.playgrid.booking.domain.Booking;
import com.playgrid.booking.domain.BookingQuote;
import com.playgrid.booking.persistence.BookingRepository;
import com.playgrid.shared.security.CurrentUser;
import com.playgrid.venue.application.VenueAccessService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class BookingController {
    private final BookingService bookingService;
    private final BookingRepository bookingRepo;
    private final VenueAccessService venueAccess;

    public BookingController(BookingService bookingService, BookingRepository bookingRepo, VenueAccessService venueAccess) {
        this.bookingService = bookingService;
        this.bookingRepo = bookingRepo;
        this.venueAccess = venueAccess;
    }

    @PostMapping("/bookings/quotes")
    public ResponseEntity<QuoteDto> quote(@Valid @RequestBody QuoteRequest req) {
        var me = CurrentUser.require();
        BookingQuote q = bookingService.createQuote(me.userId(), req.resourceId(), req.sportFormatId(),
                Instant.parse(req.startAt()), Instant.parse(req.endAt()));
        return ResponseEntity.status(HttpStatus.CREATED).body(QuoteDto.from(q));
    }

    @PostMapping("/bookings/holds")
    public ResponseEntity<BookingDto> createHold(
            @Valid @RequestBody HoldRequest req,
            @RequestHeader(value = "X-Idempotency-Key", required = false) String idemHeader
    ) {
        var me = CurrentUser.require();
        String key = req.idempotencyKey() != null ? req.idempotencyKey() : idemHeader;
        Booking b = bookingService.createHoldFromQuote(me.userId(), req.quoteId(), req.teamId(),
                req.bookingFlow(), key, req.notes());
        return ResponseEntity.status(HttpStatus.CREATED).body(BookingDto.from(b));
    }

    @GetMapping("/bookings/mine")
    public List<BookingDto> myBookings() {
        var me = CurrentUser.require();
        return bookingRepo.findByBookedByUserIdOrderByStartAtDesc(me.userId()).stream().map(BookingDto::from).toList();
    }

    @GetMapping("/bookings/{bookingId}")
    public BookingDto get(@PathVariable UUID bookingId) {
        var me = CurrentUser.require();
        Booking b = bookingService.requireBooking(bookingId);
        bookingService.requireBookingViewer(b, me.userId());
        return BookingDto.from(b);
    }

    @PostMapping("/bookings/{bookingId}/confirm")
    public BookingDto confirm(@PathVariable UUID bookingId) {
        var me = CurrentUser.require();
        return BookingDto.from(bookingService.confirmBooking(me.userId(), bookingId));
    }

    @PostMapping("/bookings/{bookingId}/cancel")
    public BookingDto cancel(@PathVariable UUID bookingId, @RequestBody(required = false) CancelRequest req) {
        var me = CurrentUser.require();
        return BookingDto.from(bookingService.cancelBooking(me.userId(), bookingId, req != null ? req.reason() : null));
    }

    @GetMapping("/owner/venues/{venueId}/bookings")
    public List<BookingDto> venueBookings(@PathVariable UUID venueId) {
        var me = CurrentUser.require();
        venueAccess.requireBookingManager(venueId, me.userId());
        return bookingRepo.findByVenueIdOrderByStartAtDesc(venueId).stream().map(BookingDto::from).toList();
    }

    @PostMapping("/owner/venues/{venueId}/bookings/walk-in")
    public ResponseEntity<BookingDto> walkIn(@PathVariable UUID venueId, @Valid @RequestBody WalkInRequest req) {
        var me = CurrentUser.require();
        Booking b = bookingService.createOfflineWalkIn(me.userId(), venueId, req.resourceId(),
                Instant.parse(req.startAt()), Instant.parse(req.endAt()),
                req.agreedTotalPaise(), req.customerNote(), req.markPaid());
        return ResponseEntity.status(HttpStatus.CREATED).body(BookingDto.from(b));
    }

    public record QuoteRequest(@NotNull UUID resourceId, UUID sportFormatId, @NotBlank String startAt, @NotBlank String endAt) {}
    public record QuoteDto(UUID id, UUID resourceId, String startAt, String endAt, long totalPaise, String currency,
                           int cancellationCutoffHours, String termsSnapshotJson, String validUntil) {
        static QuoteDto from(BookingQuote q) {
            return new QuoteDto(q.getId(), q.getResourceId(), q.getStartAt().toString(), q.getEndAt().toString(),
                    q.getTotalPaise(), q.getCurrency(), q.getCancellationCutoffHours(),
                    q.getTermsSnapshotJson(), q.getValidUntil().toString());
        }
    }
    public record HoldRequest(@NotNull UUID quoteId, UUID teamId, String bookingFlow, String idempotencyKey, String notes) {}
    public record CancelRequest(String reason) {}
    public record WalkInRequest(@NotNull UUID resourceId, @NotBlank String startAt, @NotBlank String endAt,
                                @PositiveOrZero long agreedTotalPaise, String customerNote, boolean markPaid) {}
    public record BookingDto(UUID id, String bookingRef, UUID venueId, UUID resourceId, UUID quoteId,
                             UUID bookedByUserId, UUID teamId, String startAt, String endAt,
                             String bookingFlow, String bookingStatus, String paymentSummaryStatus,
                             long quotedTotalPaise, String holdExpiresAt, String notes,
                             String cancellationReason, String confirmedAt, String createdAt) {
        static BookingDto from(Booking b) {
            return new BookingDto(b.getId(), b.getBookingRef(), b.getVenueId(), b.getResourceId(), b.getQuoteId(),
                    b.getBookedByUserId(), b.getTeamId(), b.getStartAt().toString(), b.getEndAt().toString(),
                    b.getBookingFlow(), b.getBookingStatus(), b.getPaymentSummaryStatus(), b.getQuotedTotalPaise(),
                    b.getHoldExpiresAt() != null ? b.getHoldExpiresAt().toString() : null,
                    b.getNotes(), b.getCancellationReason(),
                    b.getConfirmedAt() != null ? b.getConfirmedAt().toString() : null,
                    b.getCreatedAt().toString());
        }
    }
}
