# PlayGrid Database Reference (`MySQL 8.4 / 9.x`, `V1–V20`)

**Engine:** InnoDB · **Charset/Collation:** `utf8mb4` / `utf8mb4_0900_ai_ci` · **UUID Convention:** `CHAR(36) CHARACTER SET ascii COLLATE ascii_bin` · **Timestamps:** UTC `DATETIME(6)` · **Money:** Integer paise `BIGINT`.  
All schema changes are immutable numbered Flyway migrations under `backend/src/main/resources/db/migration/`.

## Domain Table Inventory (Verified From `V1–V20`)

### Identity, Preferences & Safety (`V1`, `V9`, `V17`, `V19`, `V20`)
- `districts` (pilot districts incl. Coimbatore, Pollachi, Mettupalayam, Udumalpet, Tiruppur, Valparai — ensured by `V18`)
- `sports`, `sport_formats` (primary sports incl. Football, Cricket, Volleyball, Basketball, Hockey, Badminton, Tennis, Table Tennis)
- `users`, `user_roles`, `role_assignments`, `refresh_tokens`, `password_recovery_tokens`
- `player_profiles` (`username` UNIQUE, `avatar_url`, `cover_url`, `cover_jpeg`, `profile_visibility`, `looking_for_team`, `temp_availability`, `available_as_guest`, `profile_theme`, `accent_preset`, `profile_layout`, `featured_team_id`, `pinned_post_id`, `privacy_reviewed_at`, `is_synthetic`)
- `player_preferences`, `sport_preferences`
- `user_blocks`, `content_reports`

### Clubs, Teams & Subscriptions (`V2`, `V12`, `V16`, `V17`)
- `subscription_plans` (`FREE/11`, `PRO/16`, `ELITE/25`, `CLUB/120`), `subscriptions`, `entitlement_history`
- `clubs`, `club_admins`, `club_announcements`
- `teams` (`elo_rating`, `cover_url`, `cover_jpeg`, `visibility`, `reliability_score`), `team_memberships` (`ADMIN`×1, `CO_ADMIN`<=2, `CAPTAIN`<=2, permanent vs guest), `team_invitations`, `team_recruitment`

### Venues, Bookings & Direct Payments (`V3`)
- `venues` (`approval_status`, `latitude`, `longitude`, `geofence_metres` 25–500), `venue_staff`, `resources`, `resource_sport_formats`, `availability_rules`, `price_rules`, `resource_blocks`
- `booking_quotes`, `bookings` (`booking_status`, `payment_summary_status`, `quoted_total_paise`), **`booking_allocations`** (protected by MySQL triggers `trg_alloc_no_overlap_ins` and `trg_alloc_no_overlap_upd`)
- `payment_obligations`, `payment_evidence`, `payment_disputes`, `payment_ledger_entries`

### Matchmaking, Challenges, Open Contracts & Series (`V4`, `V8`, `V9`, `V17`)
- `parties`, `party_members`, `play_requests`, `match_proposals`, `proposal_acceptances`, `proposal_declines`
- `challenges`, `challenge_applications`
- `open_contracts`, `contract_versions`, `contract_applications`, `contract_acceptances`, `contract_fixtures`, `contract_no_show_records`
- `series_agreements`, `agreement_versions`, `agreement_approvals`, `no_show_strikes`, `administrative_losses`
- `court_games`, `court_players` (individual 1v1 / 2v2 formats)

### Fixtures, Lineups, Attendance, Results & Rankings (`V4`, `V5`, `V11`)
- `seasons`, `fixtures`, `fixture_lineups`, `fixture_attendance`, `score_submissions`, `result_revisions`, `result_disputes`
- `team_rating_events`, `verified_team_stats`, `verified_player_stats`, `district_standings`, `reputation_reviews`, `badge_assignments`

### Social, Messaging, Notifications & Audit (`V5`, `V7`, `V10`, `V13`, `V14`)
- `media_objects`, `public_sport_photos`
- `posts`, `post_comments`, `post_reactions`, `post_bookmarks`, `social_follows`
- `conversations`, `conversation_members`, `chat_messages`
- `notifications`, `outbox_events`, `alert_deliveries`, `audit_events`

### VenueGuard Monitoring (`V6`)
- `cameras`, `monitoring_agents`, `monitoring_zones`, `monitoring_rule_configs`, `evidence_objects`, `detection_events`, `security_incidents`, `incident_transitions`, `evidence_access_logs`

### Profile Completion, Rewards & Reminders (`V20`)
- `reward_catalog` (`18` rows), `xp_level_thresholds` (`10` levels), `cosmetic_items` (`7` items)
- `user_reward_wallets` (`CHECK coin_balance >= 0`, `xp_total >= 0`, `level >= 1`)
- `user_reward_claims` (`PK (user_id, reward_code)`)
- `reward_transactions` (`UNIQUE idempotency_key`, `CHECK balance_after >= 0`, `idx_rt_user_created`, `idx_rt_synthetic`)
- `user_cosmetics` (`PK (user_id, item_code)`), `user_achievements` (`PK (user_id, badge_code)`)
- `profile_reminder_state` (`PK user_id`), `profile_reminder_log` (`UNIQUE (user_id, stage)`)

## Key Performance Indexes (`V18`, `V20`)
- `idx_posts_active_created (deleted_at, created_at DESC, id DESC)`
- `idx_posts_active_district (deleted_at, audience, district_id, created_at DESC, id DESC)`
- `idx_posts_active_audience (deleted_at, audience, created_at DESC, id DESC)`
- `idx_pr_user_post (user_id, post_id)`, `idx_pc_post_active (post_id, deleted_at)`, `idx_fx_booking_status (booking_id, status)`
- `idx_rt_user_created`, `idx_rt_synthetic`

See [ERD.md](ERD.md) for earlier schema notes.
