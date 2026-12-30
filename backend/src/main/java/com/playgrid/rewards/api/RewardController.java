package com.playgrid.rewards.api;

import com.playgrid.rewards.application.RewardService;
import com.playgrid.shared.error.ApiException;
import com.playgrid.shared.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.Map;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class RewardController {
    private final RewardService rewards;

    public RewardController(RewardService rewards) {
        this.rewards = rewards;
    }

    @GetMapping("/rewards/me")
    public Map<String, Object> myRewards() {
        return rewards.summary(CurrentUser.require().userId());
    }

    @GetMapping("/rewards/profile-completion")
    public RewardService.CompletionStatus profileCompletion() {
        return rewards.evaluateProfileCompletion(CurrentUser.require().userId(), false);
    }

    @PostMapping("/rewards/profile-completion/review-privacy")
    public RewardService.CompletionStatus reviewPrivacy() {
        var me = CurrentUser.require();
        rewards.reviewPrivacy(me.userId());
        return rewards.evaluateProfileCompletion(me.userId(), true);
    }

    @PostMapping("/rewards/cosmetics/{itemCode}/redeem")
    public Map<String, Object> redeem(@PathVariable String itemCode,
                                      @RequestBody(required = false) RedeemRequest req) {
        return rewards.redeemCosmetic(CurrentUser.require().userId(), itemCode,
                req != null ? req.idempotencyKey() : null);
    }

    @PostMapping("/rewards/vouchers/{catalogCode}/redeem")
    public Map<String, Object> redeemVoucher(@PathVariable String catalogCode,
                                             @RequestBody(required = false) RedeemRequest req) {
        return rewards.redeemVoucher(CurrentUser.require().userId(), catalogCode,
                req != null ? req.idempotencyKey() : null);
    }

    @PostMapping("/rewards/vouchers/{voucherId}/mark-used")
    public Map<String, Object> markVoucherUsed(@PathVariable UUID voucherId) {
        return rewards.markVoucherUsed(CurrentUser.require().userId(), voucherId);
    }

    @PutMapping("/rewards/cosmetics/{itemCode}/equip")
    public Map<String, Object> equip(@PathVariable String itemCode, @RequestBody EquipRequest req) {
        return rewards.setCosmeticEquipped(CurrentUser.require().userId(), itemCode, req.equipped());
    }

    @PutMapping("/rewards/reminders/preferences")
    public Map<String, String> updateReminders(@RequestBody ReminderPrefsRequest req) {
        rewards.updateReminderPrefs(CurrentUser.require().userId(), req.snoozeHours(), req.dismissed(),
                req.disabled(), req.timezone(), req.quietStartHour(), req.quietEndHour());
        return Map.of("status", "updated");
    }

    @PostMapping("/admin/rewards/adjust")
    public Map<String, Object> adminAdjust(@Valid @RequestBody AdminAdjustRequest req) {
        var me = CurrentUser.require();
        if (!me.isModeratorOrAdmin()) {
            throw ApiException.forbidden("ADMIN_REQUIRED", "Only an administrator can adjust reward balances.");
        }
        return rewards.adminAdjust(me.userId(), req.userId(), req.coinsDelta(), req.xpDelta(),
                req.reason(), req.idempotencyKey());
    }

    @GetMapping("/admin/rewards/analytics")
    public Map<String, Object> analytics() {
        var me = CurrentUser.require();
        if (!me.isModeratorOrAdmin()) {
            throw ApiException.forbidden("ADMIN_REQUIRED", "Only an administrator can view reward analytics.");
        }
        return rewards.analytics();
    }

    public record RedeemRequest(String idempotencyKey) {}
    public record EquipRequest(boolean equipped) {}
    public record ReminderPrefsRequest(Integer snoozeHours, Boolean dismissed, Boolean disabled,
                                       String timezone, Integer quietStartHour, Integer quietEndHour) {}
    public record AdminAdjustRequest(@NotNull UUID userId, long coinsDelta, long xpDelta,
                                     @NotBlank String reason, @NotBlank String idempotencyKey) {}
}
