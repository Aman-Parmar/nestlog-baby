# Nesthaven: Private Baby Log

A private, on-device baby tracker for Android + Wear OS. No account, no ads,
no analytics, no server — the app does not even hold the INTERNET permission
(CI verifies this in the merged manifest). Baby data lives in Room on the phone;
the watch logs one-tap feeds/diapers/sleep over the Wearable Data Layer.

Display name note: the working name "NestLog" collided with existing baby
trackers on Google Play, so the product is **Nesthaven**. Repo and package
(`com.singhsec.nestlog`) keep the original names.

## Free vs Pro

- **Free forever:** 1 child, all core logging (breast L/R timer, bottle, solids,
  diaper, sleep, pumping, tummy time, temperature/notes), timeline, daily totals,
  reminders, home-screen widget, basic watch logging, CSV/JSON export + import.
- **Pro** ($6.99/mo, $39.99/yr with 7-day trial, $79.99 lifetime): unlimited
  children, 7/30-day charts, wake-window estimates from your own logs, growth
  charts, milestones, pediatrician PDF summary, watch extras (pump/tummy/solids).
- Existing data is never locked if Pro lapses; export is always free.

Nesthaven is a logbook, not a medical device. It does not provide medical
advice, diagnosis, or developmental assessment.

## Build

CI (GitHub Actions) is the build machine: unit tests, lint, debug APKs, release
AABs (unsigned until the owner adds the upload key via Actions secrets), merged-manifest
no-INTERNET check, and Roborazzi screenshot recording uploaded as an artifact.

Local: JDK 17, `./gradlew :app:assembleDebug :wear:assembleDebug`.
Phone compile/target SDK 36, Wear target SDK 35, minSdk 26 / 30.

## Layout

- `app/` — phone app (Compose Material 3, Room, DataStore, WorkManager, Glance,
  Play Billing 8, biometric lock, PDF/CSV/JSON export)
- `wear/` — Wear OS app (Compose for Wear OS, Tile, complication, Data Layer)
- `docs/screenshots/` — Roborazzi screenshot set
- `docs/play/` — Play listing copy, privacy policy, Data Safety

## License

Proprietary. All rights reserved. See [LICENSE](LICENSE). No commercial use without written permission.
