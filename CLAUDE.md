# ElegenCashBook — CLAUDE.md

Offline-first Android cashbook. Income/expense tracking, cloud backup.
Full detail docs: [constitution.md](docs/constitution.md) (rules), [implementation_specs.md](docs/implementation_specs.md) (spec), [implementation_plan.md](docs/implementation_plan.md) (phased plan), [handoff_notes.md](docs/handoff_notes.md) (latest session state).

## Non-negotiable rules (constitution)

- Offline first. All ops hit local Room DB. Network only for sync.
- No transaction lost. Save local before cloud sync. Failed sync auto-retry.
- Money = `Long` paisa via `Money` value class. Never `Double`/`Float`. Zero exceptions, grep-verified.
- Auth required before cloud sync. RLS blocks cross-user access. Never log sensitive data.
- MVVM + Repository pattern mandatory. Room = local source of truth.
- UI interactions <100ms. DB queries indexed.
- Business logic needs unit tests, balance calc especially.

## Tech stack

- Kotlin only. XML Views + Material 3 (Compose migration deferred, UI-layer-only swap later).
- Hilt DI. Room (single source of truth). Coroutines + Flow, no LiveData.
- Backend: Supabase (Postgres + PostgREST + Realtime + Auth), treated as **dumb remote**. Not Firebase (needs paid Blaze plan).
- Auth: email only (magic-link or email+password). Phone = unverified identifier, not auth channel.
- WorkManager for background sync. Android Keystore + DataStore for security, not EncryptedSharedPreferences.
- Single Gradle module (multi-module only if build time hurts).

## Package structure

```
com.elegen.elegencashbook/
  core/money/       Money value class
  core/security/     Keystore, encrypted DataStore
  core/sync/         Outbox engine, pull engine, conflict resolver
  core/auth/         Session, identity invariant
  core/permission/   Capability enum, permission resolver
  core/logging/      Logger abstraction
  domain/model/      Pure Kotlin, NO Room/Supabase imports
  domain/repository/ Interfaces only
  domain/usecase/    One job each
  data/local/dao|entity|mapper/   Room entities never leave data/
  data/remote/supabase|rpc/       DTOs, PostgREST/RPC, never leave data/
  data/repository/   Repository impls
  feature/*/ui       auth, business, dashboard, book, transaction, members, sharing, reports, settings
  worker/            SyncPushWorker, SyncPullWorker, CleanupWorker
```

## Architecture boundary (non-negotiable)

```
UI (Activity) → ViewModel (StateFlow<UiState>/onEvent) → UseCase → Repository interface (domain/) → RepositoryImpl (data/) → Room
```

- `domain/` pure Kotlin. No Android/Room/Supabase import ever. Need Android SDK type (e.g. `Intent`) in a fix → new `data/` class, NOT domain interface.
- UI never imports Room/DAO/Supabase directly.
- Repo pattern flow always: interface in `domain/repository/Repositories.kt` → impl in `data/repository/RepositoryImpls.kt` → Hilt `@Binds` in `data/di/AppModules.kt`.
- Use cases: one class, `operator fun invoke(...)`, inject repo interfaces only (never DAOs). Validation (`require(...)`) lives in use case.
- ViewModel contract: `sealed interface XUiEvent`, `data class XUiState`, single `state: StateFlow<XUiState>`, single `onEvent(event)`. No other public surface.

## Conventions

- Soft delete everywhere: `deletedAt` tombstone + `restore()`. Never hard `DELETE`.
- Every write bumps sync envelope (`version`, `updatedAt`, `deviceId`, `syncState`): `newEnvelope()` on create, `.bumped()` on update. Never skip — P4 outbox depends on universality.
- Testability seams: narrow interfaces only (e.g. `ActiveIdentity`), extract exactly what a test needs. No speculative abstraction.
- Regression-proof risky fixes: break fix temporarily, confirm new test catches it specifically, restore.
- Never log balances/uids/emails/phones/tokens. Use `Logger` facade (`core/logging`), debug-gated by `BuildConfig.DEBUG`.
- Never write DB passwords to any file. Never ship `service_role`/`SECRET_KEY` client-side.
- Comments: only non-obvious *why* (hidden constraint, workaround, invariant). Never restate what code does.
- Test split: Robolectric + JUnit4 vintage for anything touching Room/Android (`data/` tests). JUnit5 + MockK/Turbine for pure-Kotlin domain/usecase tests. Check sibling test file before picking runner.
- `db.withTransaction` for multi-row writes (entity + outbox row together).

## Key decisions (don't relitigate)

- Email+password auth, not magic link (simpler, deep-link needed anyway for email confirm).
- Hosted Supabase, not local Docker (device doesn't need dev-machine Wi-Fi). `local.properties` = hosted URL + publishable key, gitignored.
- Migrations: Claude may apply them itself (Supabase connector `apply_migration`; Supabase CLI not installed). Order is fixed:
  1. Write the file to `supabase/migrations/` first (git tracks every change, including data backfills).
  2. **Fresh local backup before every apply, no exceptions.** Needs the DB password, which Claude never holds or writes to a file, so the user runs it (prompts for password; host = Session pooler from dashboard → Connect, direct host is IPv6-only):
     `/usr/lib/postgresql/17/bin/pg_dump -h <pooler-host> -p 5432 -U postgres.sczjvvcfzadjipjjecat -d postgres --schema=public --no-owner -f ~/elegen_backup_<YYYY-MM-DD-HHMM>.sql`
     Claude verifies it before applying: file non-empty, created just now, `grep -c "^COPY"` = number of public tables. No verified backup → don't apply.
  3. Apply, then verify (tables/rows/RLS) with read-only queries.
  - New RLS that keys access off a membership table needs a backfill for pre-existing rows (P6 lesson: owners lost access until `20261220000001_p6_backfill_owner_memberships.sql`).
- Identity-scoping (`IdentityManager`): guest sentinel `"guest"` vs real uid. Guest data claimed on login. Logout hides (not deletes) user rows. Legacy `"local"` owner migrated to `"guest"` once at startup.
- Ownership guard (`ownedBook(bookId)`) on every book mutation — belt-and-suspenders with UI scoping.
- `lastEntryAt` = wall-clock sync time (`MAX(b.updatedAt, MAX(t.updatedAt))`), never user-picked entry date — backdating must not distort book freshness.
- Sync paused while guest, drained on first login.
- Guest-mode choice in-memory only (`MutableStateFlow`), never persisted — fresh login prompt every cold launch.

## Current state (see handoff_notes.md for full detail)

P0–P5 done, proof gates passed. `RemotePull`, `ConflictResolver` (pure LWW, 7 unit tests), `SyncPullWorker`, `CleanupWorker` in place; two-device proof gate verified 2026-07-12 (add/delete propagation, LWW conflict winner match, uninstall/reinstall/login restore, P0–P4 regression green).

P6 (RBAC backend + permission core) done on branch `feature/p6-rbac`, proof gate passed 2026-07-12 — 22/22 pgTAP assertions green, 122/122 unit tests green. Uses its own dev Supabase project (`cashbook.permissions`), not hosted prod — not yet merged to master. `business_members`/`book_grants`/`audit_log` tables, `effective_perms()` SQL function + RLS + enforce triggers + 7 RPCs server-side; `core/permission/Permission.kt` (`PermissionResolver`) + Room mirrors client-side, wired into `BookDetailsViewModel` with no visible UI change (sharing UI is P7).

P7 (sharing UI + collaboration) code done 2026-07-12 on the same branch — `SharingRepository` (RPC-only, no local path), `MembersActivity`/`BookAccessActivity` screens, Realtime subscription on the active business while foregrounded. **Two-account/two-device proof gate not run** — needs the user, see handoff_notes.md §5 for exact steps.

## Testing / gates

- Constitution compliance check required in every plan/spec/task list. Deviations need approval + documentation.
- Regression matrix re-run at every phase gate (see implementation_plan.md §Regression matrix).
- P5 not "done" until proof gate passes on real devices: device A add → appears on B, concurrent edit → same LWW winner both sides, delete propagates, uninstall/reinstall/login → full restore — plus P0–P4 regression still green.

When build needed just tell me, don't ever try to install it yourself unless i asked it explicitly.
## Agent skills

### Issue tracker

Issues live in GitHub Issues for `mFarooqCh/ElegenKnox`, via the `gh` CLI. See `docs/agents/issue-tracker.md`.

### Triage labels

Default five-role vocabulary (`needs-triage`, `needs-info`, `ready-for-agent`, `ready-for-human`, `wontfix`). See `docs/agents/triage-labels.md`.

### Domain docs

Single-context: one `GLOSSARY.md` + `docs/adr/` at the repo root (created lazily). See `docs/agents/domain.md`.
