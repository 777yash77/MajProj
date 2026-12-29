# PlayGrid Social Engine Optimization

**Date:** 2026-12-29  
**Backend:** [SocialController.java](file:///c:/Users/yaswanth/Downloads/peekabuh/backend/src/main/java/com/playgrid/social/api/SocialController.java) + [FeedRanker.java](file:///c:/Users/yaswanth/Downloads/peekabuh/backend/src/main/java/com/playgrid/social/domain/FeedRanker.java)  
**Web:** [community/page.tsx](file:///c:/Users/yaswanth/Downloads/peekabuh/web/src/app/community/page.tsx)

## 1. Feed Modes & Honest Ranking
- Distinct SQL filters for all `7` modes: `FOR_YOU`, `LATEST`, `FOLLOWING`, `DISTRICT`, `STATE`, `NATIONAL`, `SAVED` (plus private `TEAM` feed strictly gated by active permanent membership).
- `user_blocks` and `content_reports` visibility filters execute **before** ranking.
- `FeedRanker` weights (`playgrid.feed.weights: 12,18,8,3,4,6,24,9`) blend shared sports, follows, local district/state relevance, team/club/highlight authority, prior sport engagement, and recency — no popularity-only monopoly.
- **Limitation documented:** No automated author-diversity throttling across consecutive pages beyond the `20`-row page window; `FOR_YOU` re-ranks the latest `20` visible posts (fast `11 ms` p50, avoids scanning `100k` rows).

## 2. Database & Query Optimization (`V18` + Inner `LIMIT 20`)
- Wrapped inner pagination (`SELECT p.* FROM posts p ... ORDER BY p.created_at DESC, p.id DESC LIMIT 20`) so `likes`, `comments`, `liked`, `saved`, `following_author`, `engaged`, and `public_sport_photos` only evaluate on `<= 20` rows instead of all `4,500+` posts.
- Added covering indexes in `V18` (`idx_posts_active_district`, `idx_posts_active_audience`, `idx_pc_post_active`, `idx_fx_booking_status`).
- Measured on `playgrid_sim_r2` (`4,500` posts, `9,059` reactions, `2,500` comments):
  - `feed_latest_4.5k`: `417 ms → 8 ms` p50 (`p95: 449 ms → 11 ms`, **`52×` faster**)
  - `feed_for_you_4.5k`: `408 ms → 11 ms` p50 (`p95: 444 ms → 32 ms`, **`37×` faster**)
  - `feed_district_4.5k`: `185 ms → 9 ms` p50 (`p95: 204 ms → 12 ms`, **`21×` faster**)

## 3. Interaction & Client-Side Polish
- **Optimistic updates with rollback:** Likes, bookmarks, and follows update immediately with animated filled icons (`pg-heart-pop`, `pg-pop`) and revert cleanly if the API rejects.
- **Composer draft persistence:** Post body drafts survive accidental navigation via `localStorage` (`pg-post-draft`), cleared only after server `201`.
- **Tab URL persistence:** Selected feed tab syncs with `?tab=<MODE>` so browser refresh and Back preserve context.
- **Keyset pagination:** `(created_at, id)` tie-breaking prevents duplicates across infinite scroll.
- **Media safety:** Single JPEG upload EXIF-stripped and re-encoded server-side (`SportPhotos.sanitise`). Multi-image carousel with reordering remains deferred (`SOC-002`).
