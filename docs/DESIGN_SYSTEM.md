# PlayGrid interface guide

## Foundations

Use the light canvas `#F4F6F8`, paper surfaces and ink `#101B27` for operational screens. Night mode inverts the surface hierarchy and lifts secondary text. Lime `#C5F542` belongs on the primary action within a dark surface, with dark text. Use the semantic green for links on a light background. Pair severity and status with words. A crest made from initials represents a team without uploaded artwork.

Use licensed local Manrope for reading and Barlow Condensed italic for display. Reserve the display style for short headlines. Use natural wrapping for names and amounts. Keep actions at least 44 CSS pixels high, preserve focus outlines, respect reduced motion and avoid communicating state through animation. Keep the main action visible when text zoom increases.

## Web

Extend tokens in `web/src/app/globals.css`. Use `wrap` for page width, `stack` and `flow` for vertical spacing, `split` for content with a secondary column, `two` for peers and `between` for a label and action. Use native labelled fields, fieldsets and details before custom widgets. Use links for navigation and buttons for mutations.

- `components/Nav.tsx` owns the role-aware shell. Route visibility is a convenience. Spring authorisation still applies.
- `components/ui.tsx` contains headings, icons, crests, status, feedback and result states. Use textual labels with icons and preserve table headers for screen readers.
- `components/Sports.tsx`, `Calendar.tsx`, `Applications.tsx` and `Reservations.tsx` handle shared sports, availability and operational views.
- `lib/data.ts` handles resource lifecycle. Invalidate affected resources after writes. Use background refresh only when retaining the last response is safe within the current account. Keep sensitive content scoped to its screen. Close evidence on visibility changes.
- `lib/api.ts` and `lib/live.ts` handle authenticated HTTP and the notification event stream. Never put access tokens in links. Use server-supplied paise, state and version values. A reference remains an unverified claim until the recipient confirms it.

## Flutter

Use the Material theme in `mobile/lib/main.dart`, controls in `mobile/lib/core/widgets.dart` and feature widgets under `mobile/lib/features`. Use SafeArea, scrollable forms and a lazy Feed for lists. Scope each resource by API path, watch account changes and invalidate dependencies after successful writes. Give repeated forms stable keys. Size image decodes for their display surface. Avoid persistent camera and location subscriptions.

## Review

Check signed-out, player, captain and owner views at 360, 768 and 1440 px. Include dark mode, keyboard navigation, zoom, reduced motion, offline retry and empty responses. Demo images are synthetic. Review permission denials with separate accounts on an isolated database. Keep mobile artwork small and check the performance budgets in [UI_REPORT.md](UI_REPORT.md).
