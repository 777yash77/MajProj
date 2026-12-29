package com.playgrid.beta;

import com.playgrid.shared.error.ApiException;
import com.playgrid.shared.security.CurrentUser;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Dev/test-only controller for deterministic 100-account Beta Community seeding, status, and safe cleanup.
 * Completely absent when SPRING_PROFILES_ACTIVE=prod (@Profile("(dev | test) & !prod")).
 */
@RestController
@Profile("(dev | test) & !prod")
@RequestMapping("/api/v1/dev/beta-community")
public class BetaCommunityController {
    private final BetaCommunitySeederService seeder;
    private final BetaActivitySimulator simulator;

    public BetaCommunityController(BetaCommunitySeederService seeder, BetaActivitySimulator simulator) {
        this.seeder = seeder;
        this.simulator = simulator;
    }

    private void requireAdmin() {
        if (!CurrentUser.require().isAdmin()) {
            throw ApiException.forbidden("ADMIN_REQUIRED", "Only an administrator can manage beta community seeding.");
        }
    }

    @PostMapping("/seed")
    public Map<String, Object> seed(@RequestParam(defaultValue = BetaCommunitySeederService.DEFAULT_BATCH) String batchId,
                                    @RequestParam(defaultValue = "20261229") long seed) {
        requireAdmin();
        return seeder.seed(batchId, seed);
    }

    @GetMapping("/status")
    public Map<String, Object> status(@RequestParam(defaultValue = BetaCommunitySeederService.DEFAULT_BATCH) String batchId) {
        requireAdmin();
        return seeder.status(batchId);
    }

    @DeleteMapping("/cleanup")
    public Map<String, Object> cleanup(@RequestParam(defaultValue = BetaCommunitySeederService.DEFAULT_BATCH) String batchId) {
        requireAdmin();
        return seeder.cleanup(batchId);
    }

    @PostMapping("/simulator/start")
    public Map<String, Object> startSimulator(@RequestParam(required = false) Long seed) {
        requireAdmin();
        return simulator.start(seed);
    }

    @PostMapping("/simulator/stop")
    public Map<String, Object> stopSimulator() {
        requireAdmin();
        return simulator.stop();
    }

    @PostMapping("/simulator/tick")
    public Map<String, Object> tickSimulator() {
        requireAdmin();
        return simulator.tickOnce();
    }

    @GetMapping("/simulator/status")
    public Map<String, Object> simulatorStatus() {
        requireAdmin();
        return simulator.status();
    }
}
