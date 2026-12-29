# Testing Xpense

Use synthetic entries and a spare phone or disposable emulator for tests that change dates, authentication or installed builds. Keep a separate encrypted export before testing with any real records.

## Version 1.0.0

[The signed-APK check](https://github.com/parvgotnerfed-dev/Xpense/actions/runs/52507062548) ran on Android 15. It confirmed a ₹5 Food entry, persistence after force-stop and relaunch, a warning against a ₹4 budget, Bean’s reaction, category and settings screens, calculator entry transfer and the split result. It opened the loan, trial and travel forms. These checks cover only the exercised paths. Phone-specific checks below remain manual.

The published APK has SHA-256 `ab6243fe64df08b242c3ca2d69887fae66cae9e102300b14d7db003b6cab55a3`. The thirteen local JUnit tests passed. Android lint reported no issues.

## Automated checks

```sh
./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease
```

The JUnit suite covers exact paise and aggregate overflow, exchange-rate rounding, split remainders, interest and repayments, leap years, month changes, time-zone conversion, scheduled trials, budget thresholds, day check-ins, alert exclusions, duplicate detection, pending records and authenticated backup round trips with invalid passwords and damaged files.

With one clean, unlocked English-language Android emulator connected to ADB, run `python3 scripts/phone.py` after building debug. The script adds synthetic records, force-stops and relaunches the app and saves screenshots. Do not run it on a personal ledger. GitHub Actions builds the release and signs a disposable copy with a test key for the emulator.

## Real-phone checklist

- [ ] Install the signed APK. Start with airplane mode enabled. The first screen is Add Xpense with + selected. Log ₹125.50 for Food and verify History shows it once.
- [ ] Add the 1×1 widget. From a cold start, tap +, type 99, tap Food and Add. Time five attempts. Target under five seconds excluding user authentication. Repeat with a small screen and large text.
- [ ] Rename Food, create a long custom name, then delete a used category. Existing entries retain their labels. Verify a new expense, note edit, date move, planned toggle and deletion across Insights, Budgets, Pet and History.
- [ ] Set an overall and a category limit. On day 3 of a 30-day month a ₹1,000 limit stays normal at ₹300 unplanned and turns red at ₹300.01. ₹900 planned plus ₹100 unplanned is on pace, another paisa exceeds the hard cap. Check that warnings have text in all themes.
- [ ] Check calendar long-press, no-spend check-in replacement, streak continuity at New Year and month-summary unlock on a month-end anniversary. Change time zones and confirm existing civil dates stay fixed.
- [ ] Simulate yesterday without entries. Check in and confirm neglect clears. A separate red-budget warning should persist. Mark two expenses non-essential seven days ago. Check the single review batch, answer both ways and confirm no mood penalty.
- [ ] Deny permissions. Manually log and use each tool. Enable capture, grant notification access and explicitly select a trusted test source. Use test notifications containing only synthetic data. Confirm one matched reference logs once, two same-value events without a shared reference leave the second pending, and dismissing or confirming persists after relaunch. Verify failed, refunded, incoming, promotional and OTP messages stay out. Compare locally against redacted examples from your own bank.
- [ ] Enable posting. Add a trial and a month-end bill with lead time. Check the reminder each day from the lead date through overdue days. Check off the bill and confirm the next anchored date after February. Check off a trial and verify it ends. Ensure a previously logged payment is not double counted.
- [ ] Swipe away, reboot, unlock and inspect Background health and reminder delivery. Test battery saver and any manufacturer auto-start restrictions. After an explicit force-stop reopen the app. Never rely on recovery of dismissed alerts.
- [ ] Check the INR conversion of JPY, USD and a three-decimal currency. Refresh online, retry offline, inspect the dated saved rate, then try an uncached currency with manual input. Edit the original and verify the rounded INR value.
- [ ] Split ₹1 among three people. Shares should be ₹0.34, ₹0.33 and ₹0.33. Inspect shared text. Check calculator precedence, simple and monthly compound interest, partial payment and undo. Toggle tools off and back on, preserving all data.
- [ ] Switch through light, dark, AMOLED, wallpaper colour, custom accents and six launcher aliases. Verify each opens the same ledger. Turn on biometrics. Cancel, retry, background the app, lock the phone, use the widget and tap a notification. No amounts should appear before authentication or in the Recents preview.
- [ ] Export to a new file. Change a record. Try a wrong password and a truncated copy and confirm the changed record remains. Import the intact file, verify every section, then use Undo last import. Check a denied or full storage location. Test a same-signer update with a higher version code before distributing any future update.
