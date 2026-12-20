# Group Activity Notifications come from the background pull, not push

Group Activity Notifications are raised on-device when the existing background pull (WorkManager, at most every 15 min) brings down Entries in a Group Book created by another user. We accept that delay, which can be longer under battery saver, so that we avoid adding Firebase Cloud Messaging back into the stack, along with a device-token table, a server-side FCM credential and an Edge Function. That cost isn't worth paying until users actually ask for instant alerts.

## Considered Options

- **FCM push via Supabase Edge Function / DB webhook**: instant, and FCM alone does not need the Blaze plan, but it reintroduces Firebase and puts a secret on the server. This is the planned upgrade path if the 15-min delay turns out to be a real complaint.
