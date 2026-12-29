package com.playgrid.payment.api;

import com.playgrid.payment.application.PaymentService;
import com.playgrid.shared.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import java.util.List;
import java.util.Map;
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
@RequestMapping("/api/v1/payments")
public class PaymentController {
    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @GetMapping("/bookings/{bookingId}")
    public Map<String, Object> summary(@PathVariable UUID bookingId) {
        return paymentService.bookingPaymentSummary(CurrentUser.require().userId(), bookingId);
    }

    @GetMapping("/bookings/{bookingId}/ledger")
    public List<Map<String, Object>> ledger(@PathVariable UUID bookingId) {
        return paymentService.ledgerForBooking(CurrentUser.require().userId(), bookingId);
    }

    @PostMapping("/obligations/{obligationId}/evidence")
    public ResponseEntity<Map<String, Object>> submitEvidence(
            @PathVariable UUID obligationId,
            @Valid @RequestBody SubmitEvidenceRequest req,
            @RequestHeader(value = "X-Idempotency-Key", required = false) String idemHeader
    ) {
        String key = req.idempotencyKey() != null ? req.idempotencyKey() : idemHeader;
        return ResponseEntity.status(HttpStatus.CREATED).body(paymentService.submitEvidence(
                CurrentUser.require().userId(), obligationId, req.claimedAmountPaise(),
                req.method(), req.externalReference(), key));
    }

    @PostMapping("/evidence/{evidenceId}/acknowledge")
    public Map<String, Object> acknowledge(@PathVariable UUID evidenceId, @Valid @RequestBody AckRequest req) {
        return paymentService.acknowledgeEvidence(CurrentUser.require().userId(), evidenceId, req.accept(), req.note());
    }

    @PostMapping("/obligations/{obligationId}/dispute")
    public Map<String, Object> dispute(@PathVariable UUID obligationId, @Valid @RequestBody DisputeRequest req) {
        return paymentService.raiseDispute(CurrentUser.require().userId(), obligationId, req.reason());
    }

    @PostMapping("/obligations/{obligationId}/manual-refund")
    public Map<String, Object> manualRefund(@PathVariable UUID obligationId, @Valid @RequestBody RefundRequest req) {
        return paymentService.recordManualRefund(CurrentUser.require().userId(), obligationId, req.amountPaise(), req.note());
    }

    public record SubmitEvidenceRequest(@Positive long claimedAmountPaise, String method, String externalReference, String idempotencyKey) {}
    public record AckRequest(boolean accept, String note) {}
    public record DisputeRequest(@NotBlank String reason) {}
    public record RefundRequest(@Positive long amountPaise, @NotBlank String note) {}
}
