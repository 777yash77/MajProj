package com.playgrid.match.api;

import com.playgrid.match.application.PreparationService;
import com.playgrid.shared.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/preparation")
public class PreparationController {
    private final PreparationService service;

    public PreparationController(PreparationService service) {
        this.service = service;
    }

    public record Agreement(@NotNull UUID bookingId, @NotNull UUID home, @NotNull UUID away,
                            @Min(2) @Max(30) int players, @Min(0) @Max(20) int substitutes,
                            boolean competitive, @Size(max=1000) String rules, @Size(max=500) String scoring,
                            @Size(max=500) String instructions, int version) {}
    public record Selection(@NotNull UUID teamId, @NotNull @Size(max=30) List<@NotNull UUID> starters,
                            @NotNull @Size(max=20) List<@NotNull UUID> substitutes, int version) {}
    public record Location(@NotNull Double latitude, @NotNull Double longitude, @NotNull Double accuracy,
                           @NotNull Instant observedAt, int version) {}
    public record Assistance(@NotNull UUID player, @NotBlank @Size(max=250) String reason, int version) {}
    public record Decision(int version) {}

    private UUID me() { return CurrentUser.require().userId(); }

    @PostMapping
    public Map<String, UUID> create(@Valid @RequestBody Agreement input) {
        return Map.of("id", service.configure(null, me(), input));
    }

    @PutMapping("/{id}")
    public Map<String, UUID> revise(@PathVariable UUID id, @Valid @RequestBody Agreement input) {
        return Map.of("id", service.configure(id, me(), input));
    }

    @GetMapping("/{id}")
    public Map<String, Object> detail(@PathVariable UUID id) { return service.detail(id, me()); }

    @PutMapping("/{id}/lineup")
    public void select(@PathVariable UUID id, @Valid @RequestBody Selection input) {
        service.select(id, me(), input);
    }

    @PostMapping("/{id}/gps")
    public void gps(@PathVariable UUID id, @Valid @RequestBody Location input) {
        service.checkIn(id, me(), input, null);
    }

    @PostMapping("/{id}/assist")
    public void assist(@PathVariable UUID id, @Valid @RequestBody Assistance input) {
        service.checkIn(id, me(), null, input);
    }

    @PostMapping("/{id}/{action:approve|confirm|decline|start|cancel}")
    public void act(@PathVariable UUID id, @PathVariable String action, @RequestBody Decision input) {
        service.act(id, me(), action, input.version());
    }

    @PutMapping("/venues/{id}/radius")
    public void radius(@PathVariable UUID id, @RequestParam int metres) { service.radius(id, me(), metres); }
}
