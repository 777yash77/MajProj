# PlayGrid — Final Requirements Traceability Matrix

**Date:** 2026-12-29  
**Baseline:** Commit `591385f` + local `V16` & `V17` + P1/P2 certification fixes (`MySQL 9.7.1`, Spring Boot `3.5.16`, Next.js `15.5.31`, Flutter `3.50.4`).  
**Total Applicable Requirements:** **`53`** (`43 PASS`, `6 PARTIALLY IMPLEMENTED`, `2 NOT IMPLEMENTED`, `2 BLOCKED`, `0 FAIL`, `0 NOT TESTED`).  
**Verification Percentage:** `43 / 53 × 100 =` **`81.13%`** *(all partial, unimplemented, and blocked requirements remain in denominator)*.

| ID | Requirement | Backend | Web | Mobile | Evidence / Test Coverage | Status |
|---|---|---|---|---|---|---|
| AUTH-001 | Adult (18+) registration, BCrypt, JWT + HttpOnly cookie | `AuthController`, `AuthService` | `/login` | `login_screen.dart` | `PlayGridIntegrationTest`, `smoke.spec.ts` | **PASS** |
| AUTH-002 | Duplicate email prevention | `AuthService.register` | `/login` | `login_screen.dart` | `PlayGridIntegrationTest` | **PASS** |
| AUTH-003 | Login + invalid credential `401` & malformed `400` | `AuthController.login` | `/login` | `login_screen.dart` | Live HTTP matrix (`400`/`401`), `smoke.spec.ts` | **PASS** |
| AUTH-004 | Rotating refresh token & reuse family revocation | `AuthService.refresh` (`noRollbackFor`) | `lib/api.ts` | `core/api` | `PlayGridIntegrationTest` | **PASS** |
| AUTH-005 | Logout & refresh-family revocation | `AuthController.logout` | `Nav.tsx` | `shell_screen.dart` | `smoke.spec.ts` | **PASS** |
| AUTH-006 | Strict unauth `401` & role `403` enforcement | `SecurityConfig` (`anyRequest().denyAll()`) | `Workspace` | `auth_provider.dart` | Live HTTP matrix (23 checks) | **PASS** |
| AUTH-007 | Unique lowercase username enforcement | `PlayerController`, `V17` `uq_player_username` | `/profile` | N/A | `playGrid3ContractsProfilesClubsAndSports` | **PASS** |
| AUTH-008 | Self-service account deactivation / deletion | Missing | Missing | Missing | Audited; not yet implemented | **NOT IMPLEMENTED** |
| PROF-001 | Editable player profile (name, bio, avatar, cover, jersey, foot/hand) | `PlayerController` | `/profile` | View + prefs | `v17-profile.png`, `PlayGridIntegrationTest` | **PASS** |
| PROF-002 | Profile visibility (`PUBLIC`/`PLAYERS_ONLY`/`PRIVATE`) & PII protection | `PlayerController` | `/profile` | View | Code audit (`email`/home coords omitted public) | **PASS** |
| PROF-003 | Client-side image cropper & unsaved-changes route guard | Server EXIF-strip/resize works | Partial | Partial | Backlog item in audit | **PARTIALLY IMPLEMENTED** |
| DISC-001 | Player discovery filters (sport, district, `lookingForTeam`, guest, search) | `PlayerController.search` (batched SQL) | `/find`, `/discover` | `explore.dart` | `playGrid3...`, latency `162ms → 9ms` p50 | **PASS** |
| SPORT-001 | Clean sport names (Cricket, Football, Volleyball, Basketball, Hockey, Tennis, Badminton, Table Tennis) | `V15`, `V17` (`sport_formats.name`) | All pickers | `contracts.dart`, `games.dart` | Live MySQL `sport_formats` query + IT | **PASS** |
| SPORT-002 | No "Solo" 1v1 team-sport matchmaking (`FREE_AGENT`/`GROUP`/`TEAM`) | `MatchmakingController` | `/play` | `games.dart` | `v17-play.png`, `PlayGridIntegrationTest` | **PASS** |
| TEAM-001 | Team creation auto-provisions `TEAM_GROUP` squad chat | `TeamService.createTeam`, `V16` | `/teams` | `club.dart` | Live DB (`4/4` teams have chats), IT | **PASS** |
| TEAM-002 | Max 3 active permanent teams per player (guests excluded) | `TeamService.ensurePlayerUnderPermanentLimit` | `/teams` | `club.dart` | `PlayGridIntegrationTest` (locking read) | **PASS** |
| TEAM-003 | Leadership rule: `1 Admin` + max `2 Co-admins` + max `2 Captains` (`V16`) | `TeamService`, `V16` CHECK/UNIQUE | `/teams` | `club.dart` | `cricketPreparationOfficialChatAndFeed` | **PASS** |
| TEAM-004 | Team branding (avatar/cover/bio/tagline/kit) edited only by leaders | `TeamController` | `/teams` | View | Member `403`, Captain `200` IT + `v16-teams.png` | **PASS** |
| TEAM-005 | Removed leader immediately loses privileged chat/team permissions | `current_chat_access` SQL `VIEW` | `/messages` | `messages.dart` | `cricketPreparationOfficialChatAndFeed` | **PASS** |
| TEAM-006 | Primary Admin transfer preserves valid owner | `TeamService.transferCaptain` | `/teams` | N/A | `PlayGridIntegrationTest` | **PASS** |
| CLUB-001 | Multi-team club & distinct-player cap (no double-counting) | `TeamService`, `ClubAndSubscriptionController` | `/clubs` | Read API | `playGrid3ContractsProfilesClubsAndSports` | **PASS** |
| CLUB-002 | Club details, combined match history & RBAC announcements | `ClubAndSubscriptionController` | `/clubs` | Read API | Outsider `403`, Club admin `201` IT | **PASS** |
| SUB-001 | Plan catalog (`₹0/11`, `₹499/16`, `₹1,499/25`, `₹2,999/120` — `FREE`/`PRO`/`ELITE`/`CLUB` per `AGENTS.md`) | `SubscriptionService` | `/teams` | N/A | `PlayGridIntegrationTest` *(label note in audit)* | **PASS** |
| SUB-002 | Downgrade over capacity preserves roster & blocks new adds | `SubscriptionService`, `TeamService` | `/teams` | N/A | `subscriptionDowngradePreservesRosterAndDisputeDedup` | **PASS** |
| CHAL-001 | Open challenge creation, filters & `hostReliability` | `ChallengeController` | `/challenges` | Via Home | Live HTTP + code audit | **PASS** |
| CHAL-002 | Atomic single rival accept + `OPPONENT_CONFLICT` guard + private fallback | `ChallengeController` (`FOR UPDATE`) | `/challenges` | Via Home | `PlayGridIntegrationTest` | **PASS** |
| CONTRACT-001 | Open Contract creation across all 7 types (`V17`) | `ContractController` | `/contracts` | Browse | `v17-contracts.png`, `playGrid3...` | **PASS** |
| CONTRACT-002 | Counteroffers, immutable versioning & dual acceptance (material change invalidates) | `ContractController` | `/contracts` | Browse | `playGrid3ContractsProfilesClubsAndSports` | **PASS** |
| CONTRACT-003 | Contract expiry & terminal fixture lock + outsider `403` | `ContractController` | `/contracts` | Browse | `contractStateMachineExpiryAndDisputeDeduplication` | **PASS** |
| CONTRACT-004 | Multi-match independent fixtures (cancelling #1 preserves others) | `ContractController` | `/contracts` | Browse | `playGrid3ContractsProfilesClubsAndSports` | **PASS** |
| CONTRACT-005 | Mutually accepted no-show policy & dispute path | `ContractController` | `/contracts` | Browse | `contractStateMachineExpiryAndDisputeDeduplication` | **PASS** |
| PARITY-001 | Mobile create/negotiate workflows for Contracts & Club admin | Complete | Complete | Browse-only | `contracts.dart` lists/filters only | **PARTIALLY IMPLEMENTED** |
| BOOK-001 | Half-open `[start, end)` double-booking prevention (partial overlap + midnight) | `BookingService` + MySQL triggers | `/discover` | `explore.dart` | `partialOverlapAndMidnightBookingRaceSafety` | **PASS** |
| BOOK-002 | Temporary slot hold expiry & idempotency key | `BookingService` | `/bookings` | `explore.dart` | `PlayGridIntegrationTest`, `smoke.spec.ts` | **PASS** |
| PAY-001 | Direct UPI separation (`₹1,600` venue receipt vs `₹800` team share) | `PaymentService` | `/bookings`, `/owner` | Read | `PlayGridIntegrationTest`, `smoke.spec.ts` | **PASS** |
| PAY-002 | Concurrent partial claim locking (`FOR UPDATE`) & overpayment rejection | `PaymentService` | `/bookings` | Read | `concurrentPartialPaymentsAndOverpaymentRejection` | **PASS** |
| PREP-001 | Dynamic match prep & explicit starters/subs selection (e.g. 8v8 cricket) | `PreparationService` | `/matches` | `preparation.dart` | `cricketPreparationOfficialChatAndFeed` | **PASS** |
| GPS-001 | Server-side Haversine geofence, accuracy, staleness, staff assist & premature start block | `PreparationService` | `/matches` | `preparation.dart` | `cricketPreparationOfficialChatAndFeed` (simulated coords) | **PASS** |
| GPS-002 | Physical Android hardware GPS verification | Server ready | N/A | Code ready | No physical Android phone attached | **BLOCKED** |
| RESULT-001 | Independent score submission, dispute dedup (`openCount=1`) & resolution | `MatchController` | `/matches` | `preparation.dart` | `subscriptionDowngradePreservesRosterAndDisputeDedup` | **PASS** |
| RANK-001 | Deterministic Elo replay (`1200`, `K=24`), friendlies excluded, `admin_losses` separate | `RankingService` | `/standings` | `explore.dart` | `CoreDomainAlgorithmsTest`, `PlayGridIntegrationTest` | **PASS** |
| SERIES-001 | 2-strike administrative series loss & reversal end-to-end UI + dedicated IT | `SeriesController` (BOLA fixed) | Partial | N/A | API exists; dedicated IT/UI incomplete | **PARTIALLY IMPLEMENTED** |
| SOC-001 | Posts, idempotent likes, comments/replies, bookmarks, follows, keyset pagination | `SocialController`, `FeedRanker` | `/community` | `community.dart` | `playgrid2.spec.ts` (`23` posts), IT (`25` tied rows) | **PASS** |
| SOC-002 | Multi-image social posts with reordering | Single JPEG | Single JPEG | Single JPEG | Single sanitised JPEG implemented | **PARTIALLY IMPLEMENTED** |
| MSG-001 | DMs, auto squad chats, `+ New group`, 8 wallpapers, attachments, co-admin unread fix | `MessagingController` | `/messages` | `messages.dart` | `v17-messages.png`, `playgrid2.spec.ts`, IT | **PASS** |
| MSG-002 | Official team DM identity masking + SSE live delivery | `MessagingController`, `LiveUpdates` | `/messages` | `messages.dart` | `playgrid2.spec.ts` (2 browser contexts) | **PASS** |
| NOTIF-001 | Notification inbox, unread filter & mark-all-read | `NotificationController` | `/notifications` | `notifications_screen.dart` | `cricketPreparationOfficialChatAndFeed` | **PASS** |
| SEC-001 | Horizontal/vertical RBAC, VenueGuard `403`, `Series` BOLA fix, SQLi/path safety | All controllers | All pages | Auth headers | Live HTTP matrix + `PlayGridIntegrationTest` | **PASS** |
| SEC-002 | CSRF `Origin`/`Referer` check on cookie refresh/logout | `SameSite=Strict` in `prod` | N/A | Bearer token | Defense-in-depth backlog | **PARTIALLY IMPLEMENTED** |
| SCALE-001 | Multi-node Redis rate limiting & SSE fan-out | Single-instance in-memory | N/A | N/A | Eviction added; Redis needed for scale | **PARTIALLY IMPLEMENTED** |
| VG-001 | VenueGuard cameras, dedup/cooldown, HMAC evidence, retention, edge allowlist | `VenueGuardService` | `/owner/monitoring` | `owner_monitoring_screen.dart` | IT, `smoke.spec.ts`, `monitoring-agent` `2/2` | **PASS** |
| VG-002 | Live RTSP decoding & ONNX action-recognition CV model | `DETECTOR_UNAVAILABLE` | Labelled `SIMULATED` | Labelled `SIMULATED` | No unapproved CV weights downloaded | **NOT IMPLEMENTED** |
| PERF-001 | 10k-player / 500k-message load test + real payment/FCM gateway | Local pilot measured | `25/25` built | Debug APK runs | Prod gateways & load cluster not provisioned | **BLOCKED** |
