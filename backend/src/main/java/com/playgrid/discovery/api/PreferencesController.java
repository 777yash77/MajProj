package com.playgrid.discovery.api;

import com.playgrid.discovery.application.PreferenceService;
import com.playgrid.discovery.domain.Preferences;
import com.playgrid.shared.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/me/preferences")
public class PreferencesController {
    private final PreferenceService service;
    public PreferencesController(PreferenceService service) { this.service = service; }

    @GetMapping
    public Preferences read() { return service.get(CurrentUser.require().userId()); }

    @PutMapping
    public Preferences update(@RequestBody @Valid Preferences preferences) {
        return service.save(CurrentUser.require().userId(), preferences);
    }
}