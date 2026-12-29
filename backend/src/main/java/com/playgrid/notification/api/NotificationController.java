package com.playgrid.notification.api;

import com.playgrid.notification.application.NotificationService;
import com.playgrid.notification.application.SseNotificationHub;
import com.playgrid.shared.security.CurrentUser;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {
    private final NotificationService notificationService;
    private final SseNotificationHub sseHub;

    public NotificationController(NotificationService notificationService, SseNotificationHub sseHub) {
        this.notificationService = notificationService;
        this.sseHub = sseHub;
    }

    @GetMapping
    public List<Map<String, Object>> inbox(@RequestParam(defaultValue = "false") boolean unreadOnly,
                                           @RequestParam(defaultValue = "40") int limit) {
        return notificationService.inboxForUser(CurrentUser.require().userId(), unreadOnly, limit);
    }

    @PostMapping("/{notificationId}/read")
    public Map<String, Object> markRead(@PathVariable UUID notificationId) {
        int updated = notificationService.markRead(CurrentUser.require().userId(), notificationId);
        return Map.of("updated", updated);
    }

    @PostMapping("/read-all")
    public Map<String, Object> markAllRead() {
        int updated = notificationService.markAllRead(CurrentUser.require().userId());
        return Map.of("updated", updated);
    }

    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream() {
        return sseHub.register(CurrentUser.require().userId());
    }
}
