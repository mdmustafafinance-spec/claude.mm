# SMS Expense Tracker

An Android app that builds an expense dashboard automatically from the bank,
card and UPI transaction SMS already on your phone — no manual entry, and your
messages never leave the device.

## What it does

- **Reads your SMS inbox** and parses bank / card / wallet transaction alerts into
  structured transactions (amount, debit/credit, merchant, account, date).
- **Listens for new SMS** in real time, so a transaction shows up moments after the
  bank texts you.
- **Auto-categorises** spend (Food, Groceries, Shopping, Transport, Bills,
  Entertainment, Health, Transfers, Investments, …) by merchant keywords. You can
  re-assign any transaction's category with a tap.
- **Dashboard** with total spent / received, a category donut chart, and a list of
  recent transactions, filterable by *This Month / Last Month / Last 7 Days / All Time*.
- **100% on-device.** Everything is parsed locally and stored in a local Room
  database. Nothing is uploaded anywhere.

## How it works

| Layer | Pieces |
|-------|--------|
| Parsing | `parser/SmsParser.kt` — format-tolerant regex extraction of amount, direction, merchant and account. `parser/Categorizer.kt` — keyword → category mapping. |
| Ingestion | `data/SmsReader.kt` scans the inbox via the SMS content provider; `receiver/SmsReceiver.kt` captures incoming messages live. |
| Storage | Room (`data/AppDatabase.kt`, `Transaction`, `TransactionDao`). A SHA-256 hash of each SMS is uniquely indexed so re-scans never create duplicates. |
| State | `viewmodel/ExpenseViewModel.kt` exposes period-filtered flows for totals, category breakdown and the transaction list. |
| UI | Jetpack Compose + Material 3 (`ui/`). Dashboard, permission gate, donut chart, and a bottom sheet to edit a transaction's category. |

### The parser

Banks word their alerts very differently, so the parser works off a few orthogonal
signals rather than per-bank templates:

1. **Amount** — `Rs.`, `INR`, or `₹` followed by a number (handles `1,250.50`).
2. **Direction** — debit keywords (`spent`, `debited`, `paid`, …) vs credit
   keywords (`credited`, `received`, `refund`, …).
3. **Merchant** — the phrase after `at` / `to` / `VPA` / `for`.
4. **Account** — the last 3–4 digits after `a/c` / `card ending`.

OTP and verification messages are hard-ignored even when they quote an amount
(e.g. *"OTP for txn of Rs.500"*); balance enquiries and promos are skipped unless a
real transaction verb is present.

Examples it handles:

```
Rs.499.00 spent on HDFC Bank Card xx1234 at SWIGGY on 12-06-26.   -> -₹499  Food & Dining
INR 1,250.50 debited from a/c XX5678 to VPA shop@okhdfcbank.      -> -₹1,250.50  Transfers
Your a/c XX9999 is credited with Rs.50,000.00 by SALARY.          -> +₹50,000  Income
```

The parser is covered by unit tests in
`app/src/test/java/com/smsexpense/tracker/parser/SmsParserTest.kt`.

## Permissions

The app requests `READ_SMS` and `RECEIVE_SMS` (and `POST_NOTIFICATIONS` on
Android 13+). It only reads messages to parse transactions — it never sends SMS
and never transmits message contents off the device.

> Note: Google Play restricts the SMS permissions to apps whose core function
> requires them. For an SMS-driven expense tracker this is the intended use, but
> distributing on Play requires a permissions declaration. For personal use you can
> build and install the APK directly.

## Building

```bash
./gradlew assembleDebug      # build the APK
./gradlew installDebug       # install on a connected device/emulator
./gradlew test               # run parser unit tests
```

Requires the Android SDK (API 34) and JDK 17. Minimum device API is 26
(Android 8.0).

## Tech

Kotlin · Jetpack Compose · Material 3 · Room · Coroutines/Flow
