# Issuegram — 4-Member Presentation Script & Slide Guide

> **Project:** Issuegram — Civic Issue Tracker (Android `v1.0.6` + Web `https://issuegram.web.app`)  
> **Recommended Duration:** 8–10 minutes (~2–2.5 minutes per member) + 2 minutes Q&A  
> **Team Split:** 4 speakers with balanced, non-overlapping sections and smooth handoffs

---

## Team Role Distribution

| Speaker | Name | Ownership | Slides | Time |
| --- | --- | --- | --- | --- |
| **Member 1** | `[Member 1 Name]` | Problem Statement, Product Concept & Issue Lifecycle | Slides 1–3 | ~2 min |
| **Member 2** | `[Member 2 Name]` | Android App (`v1.0.6`), Material 3 Expressive UX & Map Clustering | Slides 4–6 | ~2.5 min |
| **Member 3** | `[Member 3 Name]` | Web Platform (`issuegram.web.app`), Bento UI & Cross-Platform Parity | Slides 7–9 | ~2 min |
| **Member 4** | `[Member 4 Name]` | Firebase Backend, Security Rules, Performance, Live Demo & Conclusion | Slides 10–12 | ~2.5 min |

---

## Member 1 — Problem, Vision & Issue Lifecycle (`[Member 1 Name]`)

### Slide 1: Title & Hook
- **Visual:** Issuegram logo, Android + Web hero mockup, live URL (`issuegram.web.app`) & Release `v1.0.6`.
- **Talking Points:**
  - Introduce the team and **Issuegram**, a cross-platform civic issue tracker built like a calm, transparent social feed.
  - Core pitch: *"Reporting a pothole or broken streetlight shouldn't disappear into a black hole. Issuegram turns every report into a public, trackable timeline from open to resolved."*

### Slide 2: The Problem & Our Solution
- **Visual:** Split comparison — Traditional helpline/form (no feedback, duplicate reports, zero visibility) vs. Issuegram (public feed + live map + timestamped status timeline + official chats).
- **Talking Points:**
  - Citizens stop reporting civic problems because existing portals give no status updates or visibility.
  - Officials also struggle to show completed work publicly.
  - Issuegram brings **citizens** and **verified admins** onto one shared surface across **Android** and **Web**, authenticated via Google Sign-In so every report is accountable.

### Slide 3: Roles & Forward-Only Lifecycle
- **Visual:** Clean 5-step horizontal pipeline diagram:
  `Open → Acknowledged → Assigned → In Progress → Resolved (Locked)`
- **Talking Points:**
  - **Two clear roles:**
    - **Citizens** post photo-verified issues with GPS location, like/share community reports, edit or delete *their own* posts, and reply in their issue's **Chats** thread.
    - **Verified Admins** advance issues step-by-step through the 5-stage lifecycle and post official replies — while remaining strictly blocked from editing or deleting other people's posts.
  - Every status change stamps an immutable milestone (`Open → Acknowledged → Assigned → In Progress → Resolved`) so the community sees real progress.
- **Handoff:** *"Now `[Member 2 Name]` will walk through how we designed and built the native Android experience."*

---

## Member 2 — Android App & UX Design (`[Member 2 Name]`)

### Slide 4: Android Architecture & Material 3 Expressive
- **Visual:** Tech stack badges (`Kotlin`, `Jetpack Compose`, `Material 3 Expressive`, `Navigation3`, `Google Maps Compose`, `Firebase SDK`) + side-by-side Light/Dark screenshots.
- **Talking Points:**
  - Built natively in Kotlin with Jetpack Compose and **Material 3 Expressive** (`MotionScheme.standard()` for calm, non-bouncy utility motion).
  - Supports **Material You Dynamic Color** on Android 12+ with a high-contrast fallback palette on Android 10–11, full Light/Dark theme parity, and variable typography (`Fraunces`, `Roboto Flex`, `Roboto Mono`).
  - Shipped as signed, R8-shrunk release APKs (`arm64-v8a` + `universal`) on GitHub Releases (`v1.0.6`).

### Slide 5: Floating Dock, Fast Reporting & Interactive Map
- **Visual:** 3-screen strip — Home Feed with floating `Feed | Map` dock & `+` FAB menu, `New report` screen, and `Map` view with teardrop cluster pins.
- **Talking Points:**
  - **Floating Navigation:** A borderless `Feed | Map` pill dock with a 120Hz draw-phase spring indicator, paired with a `+` FAB menu (`Take photo` or `From gallery`) that takes users straight into reporting.
  - **Minimal `New report` Form:** Designed to take under 30 seconds — compressed evidence photo with a docked `Change`/`Retake` pill, clean label-free `Title` (3–100 chars) & `Description` (up to 500 chars) with typing-only counters, pill category chips (`Pothole`, `Streetlight`, `Garbage`, `Water`, `Drainage`, `Road`, `Safety`, `Other`), and an interactive `MapPicker` with reverse-geocoded addresses.
  - **Map Clustering:** Nearby reports group into smooth tangent **teardrop cluster pins** anchored at their bottom tip so cluster badges never cover coordinates or the user's blue GPS dot.

### Slide 6: Issue Detail, Chats & Resolution Celebration
- **Visual:** Issue Detail screen showing parallax hero photo, 5-step Status card, Location card, and `Chats` thread.
- **Talking Points:**
  - Scrolling layout flows cleanly from **Hero photo → Description → Status → Location → Chats** with a pinned collapsing top bar.
  - **Chats** keeps citizen–admin communication public and uncluttered: everyone can read, while only the reporter and verified admins can post messages.
  - When an issue reaches **Resolved**, the app locks the timeline and triggers Issuegram's single expressive celebration moment.
- **Handoff:** *"To make Issuegram accessible from any browser without installing an app, `[Member 3 Name]` will showcase our companion Web platform."*

---

## Member 3 — Companion Web App & Parity (`[Member 3 Name]`)

### Slide 7: Web Platform & Tech Stack
- **Visual:** Full-bleed desktop screenshot of `https://issuegram.web.app` + stack icons (`React`, `TypeScript`, `Vite`, `Tailwind CSS`, `Firebase Hosting`).
- **Talking Points:**
  - Deployed live on **Firebase Hosting** (`https://issuegram.web.app`) connected to the exact same `issuegram-app` Firebase backend as Android.
  - Built with React, TypeScript, Vite, and Tailwind CSS with WCAG AA/AAA contrast across Light and Dark modes using our Civic Teal (`#006874` / `#82D3DE`) and Emerald (`#1B6D3B` / `#7FD9A3`) palette.
  - Instant cross-platform sync: a report filed on Android appears live on Web in real time, and an admin status update on Web notifies the Android user immediately.

### Slide 8: Calm 16:9 Bento Layout & Responsive Design
- **Visual:** Desktop 16:9 Bento Issue Detail & `New report` studio vs. mobile browser view.
- **Talking Points:**
  - On desktop (`lg+`), Issue Detail and `New report` use a locked `100dvh` **2-column Bento grid** — Hero photo, Description, and live Map on the left; Status timeline and full-height **Chats** on the right, with zero nested box clutter.
  - On mobile browsers (`< lg`), the layout unwraps cleanly into the exact Android reading order (**Hero → Description → Status → Location → Chats**).
  - Mirrors Android's minimal `New report` polish: label-free inputs with accessible screen-reader labels, typing-only character counters, and solid `primary` selected category pills.

### Slide 9: Resilient Web Mapping
- **Visual:** Side-by-side Web Map view showing teardrop cluster pins in Light and Dark themes.
- **Talking Points:**
  - Uses the **Google Maps JavaScript API** by default with an automatic, lazy-loaded **Leaflet** fallback so the map stays 100% functional even if Maps JS quota or auth fails.
  - Both Google Maps and Leaflet share the exact same HiDPI SVG tangent **teardrop cluster pins** anchored at their bottom tip, adapting automatically to Light, Dark, and Satellite map modes.
- **Handoff:** *"Finally, `[Member 4 Name]` will cover our Firebase backend, security rules, performance optimizations, and run our live demo."*

---

## Member 4 — Backend, Security, Performance & Live Demo (`[Member 4 Name]`)

### Slide 10: Cloud Firestore Schema & Security Rules
- **Visual:** Clean 4-collection diagram (`issues`, `issues/{ticketId}/replies`, `users`, `notifications`) + security shield highlights.
- **Talking Points:**
  - **Firestore Data Model:**
    - `issues/{ticketId}` stores report metadata, compressed `photoUri`, coordinates, likes (`confirmedUserIds`), and embedded `milestones`.
    - `issues/{ticketId}/replies/{replyId}` stores immutable chat messages with server-verified `isAdmin` flags.
    - `users/{uid}` stores profiles, `isAdmin` role flags, and FCM tokens.
    - `notifications/{notifId}` drives per-user alerts.
  - **Strict `firestore.rules` Enforcement:**
    - **Forward-only linear status:** Admins can only advance status by `+1` step (`Open → Acknowledged → Assigned → InProgress → Resolved`); skipping steps, reverting, or reopening is blocked server-side.
    - **Owner-only post integrity:** Only the original reporter can edit content or delete their post — no admin (not even the app owner) can tamper with or delete another user's report.
    - **Role protection:** Users cannot self-promote; only the designated owner UID can toggle `isAdmin`.

### Slide 11: Performance, Real-Time Alerts & Quality Engineering
- **Visual:** Two-layer latency diagram (`WriteBatch` + Firestore local listener ~200ms + Gen 2 Cloud Function FCM push) & quality metrics.
- **Talking Points:**
  - **Single-Round-Trip `WriteBatch`:** Status updates and chat replies commit the issue/reply write and recipient notification atomically in one network round-trip (with cached reads on Android), eliminating UI lag when admins triage reports.
  - **Instant Notifications (Online & Background):**
    - Deduplicated real-time Firestore local alerts fire immediately while the app is active.
    - A **Cloud Functions Gen 2** Eventarc trigger (`sendIssueStatusPush`, `1 vCPU`, `512Mi`, concurrency `80`) listens to `notifications/{notifId}` creation and sends high-priority **FCM** pushes even when the app is closed or the screen is off.
  - **Engineering Quality:** Automated unit test suite (`110` Android unit tests including notification, security, and `<5ms` delete performance benchmarks), Spotless formatting, Detekt static analysis, TypeScript strict checks (`tsc --noEmit`), and zero-warning release builds.

### Slide 12: Live Demo & Conclusion
- **Visual:** QR code / link to `https://issuegram.web.app` + GitHub repos (`SVCE-ISE/Issuegram` & `SVCE-ISE/Issuegram-Web`) + "Thank You / Q&A".
- **Talking Points:**
  - Run the 90-second live Android + Web demo (script below).
  - Summarize impact: *"Issuegram delivers an end-to-end, production-deployed civic reporting platform — fast for citizens, accountable for admins, and secure by design."*
  - Open the floor for questions.

---

## Live Demo Script (90 Seconds — Coordinated Between Android & Web)

> **Setup before presenting:** Have Android (`v1.0.6`) open on a citizen account and `https://issuegram.web.app` open on an admin account side-by-side on the projector.

1. **Report on Android (25s):** Tap `+` FAB → `Take photo` (or `From gallery`) → enter a short Title + Category → show auto-detected Location pin → tap **Submit report**.
2. **Instant Cross-Platform Sync (15s):** Switch attention to Web (`issuegram.web.app`) — the newly filed issue appears live on the Feed and as a pin/cluster on the Map.
3. **Admin Triage & Chat on Web (25s):** Open the issue on Web → click **Mark as Acknowledged** → post a short official reply in **Chats**.
4. **Real-Time Alert on Android (15s):** Show the push/local notification arriving immediately on Android (`Report Acknowledged` + chat reply from sender) and open the issue to show the updated Status timeline and `Admin` badge reply.
5. **Security Proof (10s):** Briefly note that the Web admin has no Edit/Delete controls on the citizen's post — enforced both in UI and Firestore Security Rules.

---

## Expected Q&A Cheat Sheet

| Question | Crisp Answer |
| --- | --- |
| **How do you prevent fake or spam admin actions?** | Every user signs in with Google via Firebase Auth. Admin privileges (`users/{uid}.isAdmin`) can only be granted by the single owner UID, and `firestore.rules` enforces linear `+1` status transitions and blocks admins from editing or deleting citizens' posts. |
| **Why store photos as compressed data URIs instead of Cloud Storage?** | Client-side compression keeps evidence photos lightweight while allowing single-document atomic writes and zero extra Storage bucket egress or CORS complexity for rapid loading across Android and Web. |
| **What happens if Google Maps API fails or hits limits on Web?** | `CivicMapView` automatically detects Maps JS auth/load failure and seamlessly falls back to lazy-loaded Leaflet tiles with identical teardrop cluster pins and dark/satellite tile support. |
| **How do notifications work when the Android app is completely closed?** | Every status change or reply writes a `notifications/{id}` document in the same `WriteBatch`. Our Gen 2 Cloud Function (`sendIssueStatusPush`) triggers via Eventarc and dispatches a high-priority FCM push to the recipient's registered device tokens. |
| **Why is status progression locked once Resolved?** | A forward-only locked lifecycle (`Open → Acknowledged → Assigned → In Progress → Resolved`) preserves an auditable, tamper-resistant record for each ticket; if a problem recurs later, citizens file a new timestamped report linked to the same area on the map. |
