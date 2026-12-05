# Issuegram — Architecture & Product Concept

## Summary

Issuegram is a civic issue tracker that works like a social feed across **Android** (`v1.0.6`, Jetpack Compose + Material 3 Expressive) and **Web** (`https://issuegram.web.app`, React + Tailwind CSS). A citizen posts a local issue with a photo and pinned map location; verified admins advance it through a transparent, locked 5-step status timeline and communicate with the reporter in the public issue chat.

The differentiator is **transparent, forward-only public accountability**: every status milestone (`Open → Acknowledged → Assigned → In Progress → Resolved`) and every official reply is timestamped and visible to the community, with instant real-time notifications on both platforms.

## Problem

Reporting a civic problem today ends in a void — a static form, a helpline, and zero feedback. Citizens stop reporting because nothing visibly happens; officials can't demonstrate progress. Issuegram makes both sides' work visible on one shared feed and interactive map.

## Roles & Permissions

One unified app per platform backed by **Firebase Authentication (Google Sign-In)**. Roles are stored on `users/{uid}.isAdmin` in Cloud Firestore and enforced server-side by `firestore.rules`.

| Role | Who | Can do |
| --- | --- | --- |
| **Citizen** | Any signed-in user (`isAdmin: false`) | Browse feed & map, post issues, like & share issues, edit or delete **their own** posts, and reply in their own issue's **Chats** thread |
| **Admin** | Verified staff (`isAdmin: true`, granted/revoked exclusively by the app owner UID) | Everything a citizen can do, plus advance any issue's status forward one step at a time and post official **Admin** replies in any issue's **Chats** thread |

**Strict ownership integrity:**
- Only the original reporter (`reporterId == request.auth.uid`) can edit post content or delete an issue.
- No admin — including the app owner — can edit post content or delete another user's post.
- Users cannot self-escalate `isAdmin`; only the designated owner UID can manage admin status.

## Core Object: One Post = One Issue

Document path: `issues/{ticketId}` (e.g., `IG-1042`).

**Captured at post time:**

| Field | Required | Detail |
| --- | --- | --- |
| Photo | Yes | Single evidence image, client-compressed before upload and stored as `photoUri` |
| Title | Yes | Concise summary, 3–100 chars |
| Category | Yes | Single pill chip: `Pothole`, `Streetlight`, `Garbage`, `Water`, `Drainage`, `Road`, `Safety`, `Other` |
| Location | Yes | Auto-captured GPS coordinates (`latitude`, `longitude`) + reverse-geocoded place name (`locationName`, `area`), adjustable via interactive map picker |
| Description | Optional | Up to 500 chars — context, severity, or landmarks |

**System-managed fields:**
- `ticketId` (`IG-XXXXXX`), `reporterId`, `authorName`, `authorUsername`
- `status` (starts at `Open`), `createdAt`, `updatedAt` (ISO-8601 timestamps)
- `likes` (integer counter) and `confirmedUserIds` (deduplicated array of UIDs who liked the post)
- `milestones` (embedded array of `{ id, stepOrder, title, actor, timestamp, isCompleted }` tracking every completed transition)

**Deliberately excluded:**
- Citizen-set priority or due dates (reduces noise)
- Phone/email contact fields (communication stays public in the issue's **Chats** thread)
- Anonymous posting (all posts and replies are attributed via Firebase Auth)

## Lifecycle

Status progression is **strictly linear and forward-only**, enforced in `firestore.rules`:

```text
Open (1) → Acknowledged (2) → Assigned (3) → In Progress (4) → Resolved (5, locked)
```

| Transition | Actor | Notes |
| --- | --- | --- |
| `Open → Acknowledged` | Admin | Confirms the report has been reviewed |
| `Acknowledged → Assigned` | Admin | Marks the issue assigned for field action |
| `Assigned → In Progress` | Admin | Signals active work underway |
| `In Progress → Resolved` | Admin | Final confirmation dialog; permanently locks status once resolved and triggers the resolution celebration |

*Note: Legacy `Reopened` records are mapped to step 2 in security rules so they can still advance linearly to `Assigned` → `In Progress` → `Resolved`, while new transitions to `Reopened` are blocked.*

Every status update and reply writes the primary update and recipient notification atomically in a single Firestore `WriteBatch` for immediate UI feedback.

## Key Flows

1. **Report** — On Android, tap the floating `+` FAB menu (`Take photo` or `From gallery`) → full-screen minimal `New report` form (photo preview with docked `Change`/`Retake` pill, label-free `Title` & `Description` with typing-only counters, pill category selector, unified map card with dedicated `MapPicker`) → `Submit report`. On Web, the 16:9 Bento `New report` studio offers photo upload, interactive pin-drop map + `Locate` pill, and the same clean form.
2. **Explore Feed & Map** — Browse the live feed with category/status filters, or switch to the interactive **Map** view featuring bottom-anchored tangent **teardrop cluster pins** (Google Maps on Android; Google Maps with Leaflet fallback on Web) that expand cleanly without covering coordinates or the user's location dot.
3. **Track & Chat** — Open any issue for its hero photo, description, quiet reporter/date byline, 5-step **Status** timeline, **Location** map card, and **Chats** thread (publicly readable; writable by the reporter and verified admins).
4. **Real-Time Alerts** — Status changes and chat replies notify the recipient immediately via two coordinated layers: deduplicated real-time Firestore local notifications (sub-second when active) and a Gen 2 Cloud Function (`sendIssueStatusPush`) that dispatches high-priority FCM pushes when the app is backgrounded or closed.

## Screen Map

- **Android (Compact Mobile — Floating Pill Dock)**
  - **Floating Bottom Dock**: `Feed` | `Map` sliding pill switcher + companion `+` FAB menu (`Take photo`, `From gallery`)
  - **Top Bar**: `Alerts` (notification feed) and `Profile` (user's own reports, theme/account settings, owner admin management)
  - **Detail & Capture**: `Issue Detail` (`Hero → Description → Status → Location → Chats`), `New report`, and `MapPicker`
- **Web (`https://issuegram.web.app` — Responsive 16:9 Bento)**
  - **Primary Views**: `Feed`, `Map`, `New report`, `Alerts`, `Profile`, and `Issue Detail`
  - **Desktop (`lg+`)**: Locked 100dvh 2-column Bento grids for Issue Detail and New report
  - **Mobile (`< lg`)**: Stacked order matching Android (`Hero → Description → Status → Location → Chats`)

## Design Direction

Calm civic utility with a single expressive celebration on resolution:

- **Motion**: `MotionScheme.standard()` on Android (crisp, non-bouncy routine transitions; 120Hz draw-phase spring indicator on the floating dock) with reduced-motion respect. One expressive moment: the resolution celebration.
- **Color**:
  - **Android**: Material You Dynamic Color on Android 12+ (`dynamicColor = true`), falling back to the M3 Expressive palette (warm clay / teal / plum) on Android 10–11, plus semantic positive green for resolved states and full Light/Dark parity.
  - **Web**: Civic Teal primary (`#006874` light / `#82D3DE` dark) and Emerald positive (`#1B6D3B` light / `#7FD9A3` dark) with WCAG AA/AAA Light/Dark contrast parity.
- **Typography**: On Android, variable `Fraunces` (display), `Roboto Flex` (UI), and `Roboto Mono` (ticket IDs, timestamps, metadata); on Web, `Inter` with tabular numerals.
- **Surfaces & Voice**: Borderless tonal cards (`24dp`–`28dp` radii), pill actions, sentence-case headings (`New report`, `Status`, `Chats`), and quiet metadata without visual clutter.

## Technical Foundation

- **Clients**:
  - Android: Kotlin, Jetpack Compose, Material 3 Expressive, Navigation3, Google Maps Compose, Firebase SDK (`com.svce.issuegram`)
  - Web: React, TypeScript, Vite, Tailwind CSS, Google Maps JS API + Leaflet fallback (`SVCE-ISE/Issuegram-Web`, deployed via Firebase Hosting)
- **Backend (Firebase project `issuegram-app`)**:
  - **Auth**: Firebase Authentication (Google Sign-In / Android Credential Manager)
  - **Database**: Cloud Firestore collections:
    - `issues/{ticketId}` — issue document + embedded `milestones`
    - `issues/{ticketId}/replies/{replyId}` — immutable chat messages
    - `users/{uid}` — profile, `isAdmin`, and FCM device tokens
    - `notifications/{notifId}` — per-user status and reply alerts
  - **Push Notifications**: Cloud Functions Gen 2 (`sendIssueStatusPush`, `us-central1`, Eventarc trigger on `notifications/{notifId}` create, `1 vCPU`, `512Mi`, concurrency `80`) delivering FCM alerts
  - **Security**: Strict `firestore.rules` enforcing owner-only post edit/delete, linear forward-only admin status transitions, verified admin reply badges, and owner-only `isAdmin` grants
