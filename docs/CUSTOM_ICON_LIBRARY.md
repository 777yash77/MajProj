# PlayGrid Custom Icon Library

**Date:** 2026-12-29  
**Source File:** [icons.tsx](file:///c:/Users/yaswanth/Downloads/peekabuh/web/src/components/icons.tsx) (re-exported by [ui.tsx](file:///c:/Users/yaswanth/Downloads/peekabuh/web/src/components/ui.tsx)).  
**Grid & Rules:** `24×24` optical viewBox, `strokeWidth="1.85"`, `strokeLinecap="round"`, `strokeLinejoin="round"`, `filled?: boolean` variant for active nav/reaction states, zero emoji replacements for navigation or domain controls.

## 1. Icon Inventory (`76` reusable SVG icons + `10` geometric `RankEmblem` shields)

| Category | Count | Identifiers |
|---|---:|---|
| **Sports** | `10` | `FOOTBALL`, `CRICKET`, `VOLLEYBALL`, `BASKETBALL`, `HOCKEY`, `BADMINTON`, `TENNIS`, `TABLE_TENNIS`, `INDIVIDUAL_SPORT`, `TEAM_SPORT` |
| **PlayGrid-specific** | `26` | `findOpponent`, `challenge`, `contract`, `negotiation`, `contractAccepted`, `matchCentre`, `lineup`, `substitute`, `guest`, `gpsCheckIn`, `verify`, `matchReady`, `matchCompleted`, `resultConfirm`, `dispute`, `venueBooking`, `availability`, `paymentAck`, `recruitment`, `playerAvail`, `club`, `captain`, `sportsmanship`, `reliability`, `ranking`, `friendly` |
| **Social** | `15` | `home`, `explore`, `createPost`, `heart`, `comment`, `reply`, `share`, `bookmark`, `follow`, `message`, `mention`, `hashtag`, `gallery`, `bell`, `profileEdit` |
| **Core UI Utilities** | `25` | `pin`, `arrow`, `bolt`, `moon`, `sun`, `menu`, `close`, `cup`, `pitch`, `calendar`, `people`, `alert`, `camera`, `chat`, `down`, `image`, `settings`, `plus`, `edit`, `users`, `medal`, `search`, `check`, `clock`, `copy` |
| **Rank & Achievement Emblems (`RankEmblem`)** | `10` | `BRONZE`, `SILVER`, `GOLD`, `PLATINUM`, `DIAMOND`, `RELIABLE_OPPONENT`, `FAIR_PLAY`, `RISING_TEAM`, `COMMUNITY_CONTRIBUTOR`, `MOST_ACTIVE` |

## 2. Usage & Accessibility Notes
- Render with `<Icon name="contract" size={20} />` or `<Icon name="heart" filled={liked} />`.
- Zero external icon-font downloads or third-party icon packages (`0 kB` extra network requests; tree-shaken straight into route JS).
- Flutter counterpart uses Material vector icons + `RankBadge` geometric chip in [motion.dart](file:///c:/Users/yaswanth/Downloads/peekabuh/mobile/lib/core/motion.dart).
