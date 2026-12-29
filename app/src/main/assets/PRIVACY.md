# Xpense privacy policy

Effective 29 December 2026 · Version 1.0

## Your records

Xpense works without an account. Expenses, categories, notes, loans, repayments, rates, subscription dates, review decisions, budgets and check-ins are kept in the app’s private database on your device. The database relies on Android’s storage protection. App lock controls access to the interface. It does not separately encrypt the database. There are no ads, analytics SDKs or trackers.

## Payment notifications

Capture is off by default. Android notification access is broad and can expose sensitive text from other apps. When enabled, Xpense processes supported payment notifications, notifications from your default SMS app and any additional sources you select on this device. It does not request SMS inbox access. It extracts amount, time and source package and may retain one-way fingerprints of the alert and payment reference for duplicate detection, including after removal. It does not save the full notification text or send it to a server. Ambiguous items remain locally until resolved. Disable parsing in Xpense and revoke notification access in Android Settings to stop delivery.

## Network and sharing

Only a manual rate update contacts api.frankfurter.dev over HTTPS. The provider receives the currency pair, IP address and normal connection metadata. Purchase amounts, names and ledger entries are excluded. Rates are cached locally. Split results go to the app you select. Encrypted exports go to the file provider you choose, which might be a cloud provider. Those providers have their own policies.

## Controls and retention

Android handles authentication and does not send biometric templates to Xpense. App lock hides new reminder contents and protects the activity and widget flow. The widget contains only a shortcut. Icon changes are cosmetic. Android and your launcher may still identify Xpense. Standard Android backup and transfer are disabled by the app.

You can edit and delete records. Deleting a category hides it from quick entry and retains historical references. Turning off a feature keeps its records. Import keeps a local rollback copy until you clear or replace it. Clearing app storage permanently removes local records, settings and duplicate fingerprints. Delete exported files separately. Keep your passphrase safe. There is no account recovery.

## Contact

Use the project issue tracker at https://github.com/parvgotnerfed-dev/Xpense/issues for questions. It is public. Never post statements, notification text, backups, passwords or private financial information.
