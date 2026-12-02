# Product Requirement Document (PRD)
## Project Name: RunTrack
**Document Version:** 1.0  
**Target Platform:** Mobile (Android - Kotlin / Jetpack Compose)  
**Primary Focus:** Run Telemetry Tracking, Route Tracing, Multi-Date Historical Logs & Google Account Synchronization

---

## 1. Executive Summary
**RunTrack** is a performance-focused mobile fitness tracking application designed for runners to record, analyze, and review their outdoor activities. The app records critical telemetry data (total distance, elapsed time, current speed, average speed, peak speed, and breadcrumb GPS route tracing). All user logs are strictly partitioned by calendar date and automatically synchronized to the user's personal Google Account cloud storage. The visual design language is anchored in an OLED dark-mode palette highlighted by midnight-to-neon purple gradients.

---

## 2. Authentication & Data Architecture

### 2.1 Google Sign-In & Onboarding
* **Mechanism:** Single Sign-On (SSO) using Google Credential Manager / Google Identity Services (OAuth 2.0).
* **Authentication Rule:** 
  * Mandatory Google Sign-In upon first app launch.
  * Retrieval and storage of standard profile scopes (User ID, Display Name, Email, Avatar).
  * Storage permission scopes for app-specific folder access (`drive.appdata` or Firebase Authentication token linked to user Google ID).
* **Session Persistence:** Silent authentication on subsequent launches. Logout clears local auth tokens and decouples cloud background sync.

### 2.2 Storage & Cloud Synchronization Pipeline
* **Local-First Architecture:** 
  * All active metrics, GPS coordinate breadcrumbs, and session metadata must be written directly to a local database (Android Room/SQLite) in real-time.
  * Tracking operates 100% offline without network reliance.
* **Google Account Synchronization:**
  * Once a run session is finalized, a background worker (`WorkManager`) packages the session into an immutable JSON payload.
  * When internet connectivity is detected, the worker uploads the session to the runner's Google Drive App Data folder (`/appDataFolder/runs/{run_id}.json`) or user-keyed Cloud Firestore.
  * On a new device or reinstallation, signing into the same Google account pulls down historical run records and repopulates the local database.

---

## 3. Functional Requirements & Feature Specifications

### 3.1 Real-Time Run Telemetry Engine
* **Background Tracking Service:** 
  * Implemented via an Android Foreground Service (`FOREGROUND_SERVICE_LOCATION`) displaying a persistent notification to prevent OS-level termination.
  * Location polling via `FusedLocationProviderClient` with `PRIORITY_HIGH_ACCURACY` set to a 1-second interval or a 2-meter displacement threshold.
* **Outlier & Noise Filtering:**
  * Coordinates with horizontal accuracy error greater than $15\text{ m}$ ($accuracy > 15$) are discarded to eliminate erratic jumps and false top-speed spikes.
* **Computed Telemetry Metrics:**
  * **Distance ($km$):** Cumulative geodesic distance computed via the Haversine formula or `Location.distanceBetween()` between sequential valid points.
  * **Duration ($HH:MM:SS$):** Active workout timer. Must pause incrementing when the user toggles "Pause".
  * **Current Speed ($km/h$):** Instantaneous velocity derived from hardware location stream ($v_{km/h} = v_{m/s} \times 3.6$).
  * **Average Speed ($km/h$):** Calculated dynamically as:
    $$\text{Average Speed} = \frac{\text{Total Distance in km}}{\text{Total Active Hours}}$$
  * **Top Speed ($km/h$):** Peak valid instantaneous speed recorded during the session.
  * **Route Path Tracing:** Ordered array of `(latitude, longitude, timestamp)` points continuously drawn as a polyline layer over the map.

### 3.2 Date Management, Daily Rollovers & Multi-Date Logs
* **Attribution Rules:**
  * Every workout log is linked to an immutable calendar date string in `YYYY-MM-DD` format.
  * Date assignment is determined by the session's initial start timestamp.
* **Automatic Day Rollover:**
  * When the physical device crosses midnight (00:00:00), the app automatically updates the "Today" index. 
  * Workouts started prior to midnight stay cataloged under the original date unless explicitly configured by the user.
* **Interactive Date Picker & Historical Browser:**
  * A horizontal scrolling date strip (calendar bar) on the main dashboard showing days, dates, and run indicators (dots for days with logs).
  * A full calendar modal view to pick any custom past date.
  * Selecting a date updates the dashboard to present that specific day's metrics:
    * Total distance accumulated on that date.
    * Total time spent running on that date.
    * List of discrete runs completed during that date.

---

## 4. UI/UX Design System & Styling Specifications

### 4.1 Color System
* **Surface / App Canvas:** Pitch Black (`#0B0B0E`) and Deep Obsidian (`#121216`).
* **Card & Tile Gradient:** Linear gradient from Deep Midnight Plum to Royal Dark Purple:
  * Start: `#180D26`
  * End: `#2D124D`
  * Border Stroke: 1px outline with 30% alpha purple (`rgba(168, 85, 247, 0.3)`).
* **Accents & Glowing Highlights:** 
  * Electric Violet (`#A855F7`)
  * Neon Lilac (`#C084FC`)
* **Text Hierarchy:**
  * Primary Numeric Figures: Pure White (`#FFFFFF`), bold, monospace/tabular formatting.
  * Secondary Labels / Units: Muted Lavender Grey (`#A1A1AA`).

### 4.2 Component Design
* **Metric Tiles:** Rounded containers (`16dp` corner radius) styled with purple gradient fills, containing:
  * Top label in small caps (e.g., `AVG SPEED`).
  * Big bold metric readout (e.g., `11.4`).
  * Small inline unit string (e.g., `km/h`).
* **Gradient Toggles & Switch Controls:**
  * Custom pill-shaped toggles.
  * Inactive state: Deep charcoal track (`#1F1F24`) with muted grey thumb.
  * Active state: Gradient track (`#6D28D9` $\rightarrow$ `#A855F7`) with glowing white/lilac thumb.
* **Map Display Styling:**
  * Custom dark vector styling JSON for Google Maps (black water, dark grey roads, hidden commercial clutter).
  * Route polyline drawn in high-contrast glowing neon purple (`#C084FC`, stroke width `12px`).
  * Current position marker: Pulsing concentric purple ring.

---

## 5. Screen Inventory & Flow

```
[ Splash Screen ] 
       │
       ▼
[ Google Auth Gate ] ────(Authenticated)────► [ Home Dashboard ]
                                                      │
         ┌────────────────────────────────────────────┼──────────────────────────┐
         ▼                                            ▼                          ▼
 [ Multi-Date Selector ]                     [ Active Run Tracker ]      [ Profile & Cloud Sync ]
 (Browse past runs by date)                  (Map + Live Telemetry)      (Google Account status)
         │                                            │
         ▼                                            ▼
 [ Run Detail View ]                         [ Run Summary Modal ]
 (Route trace + day stats)                   (Save & Upload to Google)
```

1. **Auth Gate:** Google Sign-in trigger and profile verification.
2. **Dashboard:** Primary hub showing selected date, aggregate daily metrics, quick date-switcher strip, and "START RUN" primary CTA button.
3. **Active Run Screen:** Full-screen or split dark map showing real-time polyline, glowing telemetry tiles (Distance, Speed, Avg Speed, Top Speed, Timer), and Pause/Finish gradient toggle buttons.
4. **Run Summary Screen:** Complete session post-mortem with full route visual, stats breakdown, and Google account auto-sync confirmation indicator.
5. **History / Multi-Date Screen:** Calendar picker with historical day logs, aggregate day stats, and list of saved runs.

---

## 6. Data Model & Storage Schema

### 6.1 Database Entity: `RunRecord`
```json
{
  "runId": "run_982341_20261102_073000",
  "userId": "google_1092837461928374",
  "dateString": "2026-11-02",
  "startTimeEpochMs": 1793604600000,
  "endTimeEpochMs": 1793607000000,
  "durationSeconds": 2400,
  "distanceMeters": 6240.8,
  "avgSpeedKmh": 9.36,
  "topSpeedKmh": 13.85,
  "syncStatus": "SYNCED",
  "googleDriveFileId": "1a2b3c4d5e6f7g8h9i0j",
  "routePoints": [
    {
      "latitude": 28.6139,
      "longitude": 77.2090,
      "altitude": 216.4,
      "speedKmh": 8.4,
      "timestampEpochMs": 1793604601000
    },
    {
      "latitude": 28.6142,
      "longitude": 77.2093,
      "altitude": 216.5,
      "speedKmh": 9.1,
      "timestampEpochMs": 1793604603000
    }
  ]
}
```

---

## 7. Non-Functional & System Requirements

* **OS Platform:** Android 10.0 (API Level 29) and higher.
* **Required Manifest Permissions:**
  * `android.permission.ACCESS_FINE_LOCATION`
  * `android.permission.ACCESS_COARSE_LOCATION`
  * `android.permission.ACCESS_BACKGROUND_LOCATION`
  * `android.permission.FOREGROUND_SERVICE`
  * `android.permission.FOREGROUND_SERVICE_LOCATION`
  * `android.permission.INTERNET`
  * `android.permission.POST_NOTIFICATIONS`
* **Performance Benchmark:** Battery consumption must not exceed 6–8% per continuous hour of active GPS tracking.
* **Reliability:** Background service must withstand device standby and deep sleep without terminating location collection or dropping timer count.