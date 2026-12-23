# Play Console declarations — Nesthaven

## Data Safety form answers
- Does your app collect or share any of the required user data types? **No.**
  - No INTERNET permission in the merged manifest (CI-verified every build).
  - No analytics, ads, crash-reporting, or tracking SDKs.
  - No account; no server operated by us.
  - Baby records are entered by the parent and stored only in the app's
    on-device database. Android cloud backup and device transfer are disabled
    for app data (`allowBackup=false`, data-extraction rules exclude all domains).
  - Export (CSV/JSON/PDF) is user-initiated to a destination the user picks via
    the system file picker/share sheet; that is not collection by us.
  - Watch ↔ phone sync uses the Wearable Data Layer between the user's own
    paired devices; nothing is sent to us.
  - Purchases are processed by Google Play; we receive only entitlement status
    on-device from Play Billing. We do not receive payment details.
- Is all user data encrypted in transit? **Not applicable — no data is transmitted to us.**
- Do you provide a way for users to request data deletion? Data lives only on
  the device: deleting a child profile in-app deletes its records; uninstalling
  removes all app data. (Answer the form's deletion question accordingly; there
  is no server-side account to delete.)

## Target audience and content
- Target age groups: **18 and over only** (the app is operated by parents/caregivers).
- Do NOT select any child age group. The app is not designed for children and
  contains no child-directed content, ads, or in-app purchases aimed at children.
- Appeals to children: No. Store copy and imagery are parent-facing.

## Content rating questionnaire (expected: Everyone / PEGI 3 equivalent)
- Violence, sexual content, language, controlled substances, gambling: None.
- User-generated content shared with others: No (no sharing features, no network).
- Location sharing: No.
- Digital purchases: Yes (Pro subscription + lifetime one-time purchase).
- Ads: No.

## Ads declaration
- Contains ads: **No.**

## App access
- All functionality is available without login or credentials. Reviewers can use
  "Explore with sample data first" on the welcome screen to see charts/growth
  populated; Pro screens show the paywall (no test account exists or is needed).

## Permissions justification
| Permission | Why |
|---|---|
| POST_NOTIFICATIONS | Optional feeding-interval reminder the parent turns on in Settings. |
| USE_BIOMETRIC | Optional app lock (fingerprint/face/device PIN). |
| VIBRATE | Confirmation haptic on watch quick-log; timer feedback. |
| com.android.vending.BILLING (via Billing library) | Google Play purchases for Pro. |
| WAKE_LOCK / RECEIVE_BOOT_COMPLETED (via WorkManager) | Deliver the opt-in reminder after reboot/doze. |
| (removed) INTERNET, ACCESS_NETWORK_STATE | Declared by Billing/Wearable libraries, removed via manifest merger: Billing uses Play Store IPC, Data Layer is carried by Play services. App process needs no network. |

No location, contacts, camera, microphone, SMS, phone, storage (SAF only),
health-connect, or advertising-ID access.

## Health declaration
- Nesthaven is a parent logbook (Parenting category), not a medical device.
  No diagnosis, treatment, feeding recommendations, or developmental screening.
  Temperature/growth are record fields; wake-window output is descriptive
  arithmetic on the parent's own logs and is labelled as an estimate, not
  medical guidance. If Play Console asks health-app questions, answer as a
  tracking/logbook app with no medical claims and no Health Connect access.
