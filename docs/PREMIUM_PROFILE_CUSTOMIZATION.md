# PlayGrid Premium Profile Customization

**Date:** 2026-12-29  
**Schema:** [V19__profile_themes_and_pins.sql](file:///c:/Users/yaswanth/Downloads/peekabuh/backend/src/main/resources/db/migration/V19__profile_themes_and_pins.sql)  
**Backend:** [PlayerProfile.java](file:///c:/Users/yaswanth/Downloads/peekabuh/backend/src/main/java/com/playgrid/identity/domain/PlayerProfile.java), [PlayerController.java](file:///c:/Users/yaswanth/Downloads/peekabuh/backend/src/main/java/com/playgrid/identity/api/PlayerController.java)  
**Web:** [profile/page.tsx](file:///c:/Users/yaswanth/Downloads/peekabuh/web/src/app/profile/page.tsx)

## 1. Persisted Customization Capabilities (Zero Fake Controls)
- **6 Curated Themes:** `CLASSIC`, `STADIUM`, `MIDNIGHT`, `MINIMAL`, `COMPETITIVE`, `COMMUNITY` (enforced via SQL `CHECK` constraint `chk_profile_theme` + server allowlist).
- **6 Contrast-Safe Accent Presets:** `PITCH_GREEN`, `ELECTRIC_LIME`, `ROYAL_BLUE`, `CRIMSON`, `AMBER`, `SLATE` (automatically tuned in dark mode for readability; SQL `CHECK` constraint `chk_accent_preset`).
- **3 Layout Densities:** `BALANCED`, `COMPACT`, `SHOWCASE` (SQL `CHECK` constraint `chk_profile_layout`).
- **Pinned Post:** Validated server-side (`POST_NOT_YOURS` rejects pinning another player's post!).
- **Featured Team:** Validated server-side (`TEAM_NOT_YOURS` rejects non-member team selection!).
- **Team Branding Columns:** `teams.secondary_color` & `teams.motto` added in `V19` for team customization continuity.
- **Existing Identity Fields (`V16`/`V17`):** Display name, unique lowercase username, avatar & cover JPEG (EXIF-stripped), bio, preferred sports, positions, skill level, jersey number (`0–99`), preferred foot/hand, regular & temporary availability, `Looking for team` & `Available as guest` badges, profile visibility (`PUBLIC` / `PLAYERS_ONLY` / `PRIVATE`), direct message & stats privacy toggles.

## 2. Live Preview, Safety & Achievements
- Clicking theme / accent / layout controls updates the profile header **live** before saving, flags `Unsaved changes`, and offers one-click `Reset theme`.
- **Achievements tab:** Computes restrained `RankEmblem` badges strictly from verified `appearances`, `wins`, published posts, and profile completion (`100%`) — users cannot edit or falsify official statistics.
- **Regression test:** `ReleaseCertificationIntegrationTest.profileCustomizationPersistenceAndOwnership` verifies persistence (`STADIUM` / `ROYAL_BLUE` / `SHOWCASE`) and cross-user `pinnedPostId` denial.
