# PlayGrid Entity-Relationship Diagram (MySQL 8.4 / 9.x)

Full DDL is authoritative in `backend/src/main/resources/db/migration/V1..V15__*.sql`.

```mermaid
erDiagram
    users ||--o{ user_roles : has
    users ||--o{ refresh_tokens : holds
    users ||--|| player_profiles : owns
    districts ||--o{ player_profiles : locates
    sports ||--o{ sport_formats : defines

    clubs ||--o{ teams : groups
    sport_formats ||--o{ teams : configures
    teams ||--o{ team_memberships : contains
    users ||--o{ team_memberships : joins
    teams ||--o{ team_invitations : issues
    subscription_plans ||--o{ subscriptions : governs
    subscriptions ||--o{ entitlement_history : logs

    users ||--o{ venues : owns
    venues ||--o{ venue_staff : authorizes
    venues ||--o{ resources : offers
    resources ||--o{ booking_quotes : prices
    resources ||--o{ resource_blocks : blocks
    resources ||--o{ booking_allocations : excludes_overlap
    bookings ||--o{ booking_allocations : reserves
    bookings ||--o{ payment_obligations : tracks
    payment_obligations ||--o{ payment_evidence : claims
    payment_obligations ||--o{ payment_disputes : disputes
    bookings ||--o{ payment_ledger_entries : audits

    teams ||--o{ challenges : hosts
    challenges ||--o{ challenge_applications : receives
    series_agreements ||--o{ agreement_versions : snapshots
    agreement_versions ||--o{ agreement_approvals : records
    series_agreements ||--o{ fixtures : schedules
    series_agreements ||--o{ no_show_strikes : penalizes
    no_show_strikes ||--o{ administrative_losses : triggers
    fixtures ||--o{ fixture_attendance : checks_in
    fixtures ||--o{ score_submissions : collects
    fixtures ||--o{ team_rating_events : updates_elo
    seasons ||--o{ district_standings : ranks

    venues ||--o{ cameras : monitors
    cameras ||--o{ monitoring_zones : defines
    cameras ||--o{ monitoring_rule_configs : configures
    venues ||--o{ monitoring_agents : authenticates
    cameras ||--o{ detection_events : emits
    security_incidents ||--o{ incident_transitions : audits
    evidence_objects ||--o{ evidence_access_logs : tracks

    users ||--o{ post_bookmarks : saves
    posts ||--o{ post_bookmarks : bookmarked
    users ||--o{ social_follows : follows
    post_comments o|--o{ post_comments : replies
    venues o|--o{ conversations : supports
    users ||--o{ notifications : receives
    outbox_events ||--o{ alert_deliveries : records
```

## Critical Constraints & Indexes
- V11–V15 add fixture agreement versions, geofences, roster acceptance and substitute fields, two unique extra administrator slots per team, private message media and retry IDs, the current_chat_access view, social cursors and a catalog usable without the demo profile. See [migration details](PLAYGRID_2_PROGRESS.md).
- `booking_allocations`: composite index `(resource_id, allocation_status, start_at, end_at)` + `BEFORE INSERT` / `BEFORE UPDATE` triggers (`trg_alloc_no_overlap_ins`, `trg_alloc_no_overlap_upd`) rejecting overlapping `[start_at, end_at)` active intervals (`HOLD`, `AWAITING_CONFIRMATION`, `CONFIRMED`, `MANUAL_BLOCK`, `MAINTENANCE`) with `SIGNAL SQLSTATE '45000'` (`ex_no_overlapping_active_allocation`)
- `user_blocks`: `BEFORE INSERT` trigger `trg_user_blocks_no_self_ins` rejecting self-blocks (`chk_no_self_block`)
- `team_memberships`: stored generated column `active_member_guard` + `UNIQUE KEY uq_active_team_member (team_id, active_member_guard)` + `CHECK (NOT (role='GUEST' AND is_permanent=TRUE))`
- `court_games`: stored generated column `active_booking_id` + `UNIQUE KEY court_game_booking (active_booking_id)`
- `bookings`: unique idempotency index `(booked_by_user_id, idempotency_key)`
- `payment_evidence`: unique `idempotency_key`
- `detection_events`: unique `(venue_id, external_event_id)`
- `no_show_strikes`: unique `(series_id, fixture_id, offending_team_id)`
- `fixture_attendance`: unique `(fixture_id, user_id)`
