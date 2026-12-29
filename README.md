# Xpense

Track INR spending offline. Enter an amount, tap a category and hit **Add**. The centre **+** always comes back to this keypad. A one-cell home screen widget opens it directly.

[Get the APK](https://github.com/parvgotnerfed-dev/Xpense/releases/latest) · [Privacy policy](app/src/main/assets/PRIVACY.md) · [Terms of service](app/src/main/assets/TERMS.md) · [Phone test checklist](TESTING.md)

<p>
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="23%" alt="Quick entry with Food selected">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" width="23%" alt="Monthly insights and spending calendar">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" width="23%" alt="Bean checks in when spending is high">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4.png" width="23%" alt="An equal bill split">
</p>

## Daily use

- **Add Xpense** uses Indian digit grouping. Hold backspace to clear. The pencil manages categories. Long-press a category to edit it or swipe sideways for additional categories. Deletion keeps old entries readable.
- **History** holds edits, deletions, no-spend check-ins and unresolved alerts. Record a note, adjust a date, mark a planned bill or change whether a purchase is non-essential here. Shopping and Fun default to non-essential. After seven local calendar days, review those purchases together. Answers never affect the pet.
- **Budgets** lets you choose an overall limit and individual category limits for each month. You can copy missing limits from the preceding month. The bar turns red when spending exceeds the limit, or when unplanned spend as a share of that limit is over 20 percentage points ahead of the calendar. The current day counts toward elapsed days. Planned recurring bills still count toward the hard limit.
- **Bean** reacts to missed days and red budgets. Logging today or selecting **Spent nothing today** clears a missed check-in. A current warning stays visible. Logging on a no-spend day automatically removes its check-in.
- **Insights** groups totals by category and day. Hold a calendar day for the detail. Tap the month heading to return to today. Monthly summaries unlock one calendar month after the first ledger is created.

## Optional tools

The top-left menu opens travel conversion, an equal split with text sharing, arithmetic, the loan log, subscriptions and free trials. Settings can hide each tool without removing its data. The loan ledger is separate from purchases. Interest uses actual days divided by 365. Compound interest capitalises monthly on anchored anniversaries. Payments reduce accrued interest first. A checked monthly bill advances one cycle, keeping the original day across short months. Trials are one-time. You decide whether checking off should also add a planned expense.

INR is the home currency. **Update rate** asks [Frankfurter](https://frankfurter.dev/) for the currency pair over HTTPS. The amount stays local. The form starts with the dated cached rate if one exists. A manual rate also works offline. The original amount and currency, exchange rate, source date or manual indicator and rounded INR value stay attached to each travel entry.

## Payment notifications and reliability

Open **Settings → Permissions and auto-capture**. Allow posting for reminders. To opt in to parsing, enable capture and grant Android notification access. Choose additional trusted bank apps if needed. Turn off parsing and revoke access there to stop delivery. Xpense reads posted notifications, including those of the default SMS app. There is no SMS inbox permission. Common UPI sources include Google Pay, BHIM, PhonePe and Paytm.

The parser recognises selected English formats. Android may hide notification text. The parser skips known failure, OTP, promotional, refund and credit wording. It matches stable payment-reference fingerprints and identical events. Equal amounts close in time with missing reference evidence wait for review. Pending items never time out or count against spending. Unknown formats can be missed or misclassified. Compare History with your statements.

An inexact 9 am local alarm, a persisted periodic system job, reboot, time-change and package-replacement receivers and a foreground catch-up check all call the same reminder logic. The listener requests a rebind after disconnection and considers still-active notifications since opt-in. **Background health** shows permission and connection state. Android can delay work under Doze, block it after force-stop or prevent reading some notifications. Reopen after force-stop. If needed, allow background activity and manufacturer auto-start. The app cannot recover every dismissed notification, and has no always-running foreground service.

## Protection and transfer

Settings offers system, light, dark and true-black AMOLED appearances, wallpaper colour on supported Android 12+ devices, fixed accents and six launcher aliases. Disguise only changes launcher appearance. Lock uses Android biometrics or the device credential. It protects entry through the widget and reminder taps and hides task previews. The local SQLite file relies on Android app isolation and device storage encryption.

Use **Settings → Data transfer** to create a passphrase-protected .xpn file. Save to a new location and keep the password separately. The entire ledger, including pending alerts, is authenticated and validated before a transactional replacement. An undo copy stays locally until replaced or cleared. A restore leaves device authentication, permissions and preferences alone. Limits are 32 MiB and 300,000 rows. Keep tested exports before uninstalling or moving between signing identities.

## Build

Use JDK 17, Android platform 36 and build tools 36.0.0. Set ANDROID_HOME to your SDK. On Windows use gradlew.bat. The first dependency download needs network access.

```sh
./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Android 9 or later is required. The unsigned release is generated at `app/build/outputs/apk/release/app-release-unsigned.apk`. Use Android SDK apksigner with your private key for distribution. The public release certificate SHA-256 is `40DF0027121FCBC23DDFAF58BC6F83A602ADDD2EB7F76FC55A2B2B08736389FD`. Never commit the signing key. Android requires a compatible signer for in-place updates.

## Implementation choices

| Component | Why |
| --- | --- |
| Java 17, Android Gradle Plugin and Gradle | Native Android integration and local JVM tests for deterministic business logic. The wrapper pins the Gradle version and distribution digest. |
| Material Components for Android and AndroidX Core | Material 3 controls, dynamic colour, window insets and vector drawing. Bean and the interface icons are original canvas and vector artwork. |
| AndroidX Biometric | System authentication and device-credential fallback across supported versions. |
| SQLiteOpenHelper | Private, offline transactions without an extra database SDK. Schema upgrades fail closed until a migration is explicitly implemented. |
| java.time, BigInteger and BigDecimal | Civil dates, integer minor units, exact totals, decimal FX and interest. No floating-point money. |
| Java cryptography APIs | AES-256-GCM for authenticated exports, PBKDF2-HMAC-SHA256 with 600,000 iterations, fresh salt and nonce. |
| NotificationListenerService, AlarmManager and JobScheduler | Native notification intake and redundant scheduling without proprietary push or exact alarm access. |
| HttpsURLConnection | One user-initiated exchange-rate endpoint without an extra networking stack. |
| JUnit 4 and Python with ADB | Isolated domain tests and an emulator smoke test. Neither ships with the app. |

Book, Rules and Capture are Android-independent. Ledger serialises writes and publishes snapshots. Vault owns versioned row encoding and backup validation. A sync-enabled fork can add repository and conflict-handling code at the Ledger boundary without embedding accounts in the UI or money calculations.

## Distribution

GPL-3.0-or-later. The project uses open-source runtime dependencies, public Maven repositories and no proprietary SDKs, ad libraries, analytics, proprietary push or tracking. Gradle dependency metadata embedding is disabled. Fastlane listing text is under `fastlane/metadata/android/en-US`. F-Droid can build the app subdirectory using Gradle and a separate signing identity. No F-Droid listing or review is implied.

[Source licence](LICENSE) · [Third-party notices](NOTICE.md)
