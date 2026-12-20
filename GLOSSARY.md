# ElegenCashBook

Offline-first cashbook for recording money in and money out, grouped into books inside businesses, with optional cloud sync and sharing.

## Language

### Records

**Business**:
A top-level container of **Books**, owned by one user and optionally shared with members.
_Avoid_: Company, workspace

**Book**:
A named ledger inside a **Business** holding **Entries** and a running balance.
_Avoid_: Cashbook (as a noun for one ledger), account

**Entry**:
One cash-in or cash-out record in a **Book**, with an amount, a remark and a user-picked date.
_Avoid_: Transaction (in user-facing text), record

**Group Book**:
A **Book** that at least one person other than you can access, through **Business** membership or a direct grant.
_Avoid_: Shared book, team book

### Notifications

**Daily Reminder**:
A once-a-day prompt, at a time the user picks, to add **Entries**, skipped on days the user already has an **Entry** dated that day.

**Group Activity Notification**:
An alert that someone other than you added **Entries** to a **Group Book**, grouped per **Book**.
_Avoid_: Team alert, push

### Device features

**Backup**:
A sync the user starts by hand: upload every local change, then download everything from the cloud.
_Avoid_: Export (that is a file, which Backup is not)

**App Lock**:
Requiring the phone's own biometric or screen lock to open the app.

**Calculator Style**:
The amount-field calculator variant a user has chosen: Inline, Keypad or Tally.
