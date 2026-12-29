package com.playgrid.court.api;

import com.playgrid.court.application.CourtService;
import com.playgrid.shared.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/courts")
public class CourtController {
    private final CourtService service;

    public CourtController(CourtService service) { this.service = service; }

    public record Invitation(@NotNull UUID formatId, UUID bookingId, UUID invitedId, boolean partner,
                             @Size(max=140) String place, Instant startAt, Instant endAt,
                             @Min(0) @Max(100000000) long totalPaise) {}
    public record Score(@NotNull @Min(0) @Max(99) Integer home, @NotNull @Min(0) @Max(99) Integer away) {}

    @GetMapping("/players")
    public List<CourtService.Candidate> players(@RequestParam String sport) {
        return service.players(CurrentUser.require().userId(),sport);
    }

    @GetMapping
    public List<CourtService.Game> games() { return service.list(CurrentUser.require().userId()); }

    @PostMapping
    public Map<String,UUID> create(@Valid @RequestBody Invitation request) {
        return Map.of("id",service.create(CurrentUser.require().userId(),request));
    }

    @PostMapping("/{id}/{action:join|decline|cancel|attend}")
    public Map<String,String> act(@PathVariable UUID id, @PathVariable String action,
                                  @RequestParam(required=false) Integer expectedJoined) {
        return service.act(CurrentUser.require().userId(),id,action,null,expectedJoined);
    }

    @PostMapping("/{id}/scores")
    public Map<String,String> score(@PathVariable UUID id, @Valid @RequestBody Score score) {
        return service.act(CurrentUser.require().userId(),id,"scores",score,null);
    }

    @GetMapping("/record")
    public List<Map<String,Object>> record() { return service.record(CurrentUser.require().userId()); }
}