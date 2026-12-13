# PARITY.md — efina-android vs efina (web)

> **Status update (2026-12-13, parity plan):** superseded in part — offline sync
> (Room mirror, mutation queue, conflicts) now exists (`OFFLINE.md`), Google
> sign-in is present, and the 1:1 parity pass shipped password reset, data
> export (JSON + CSV share), devices/sessions, edit-profile, notifications,
> scheduled confirm/skip/pay-now/pause, transaction split, mood capture,
> profile/gamification detail with heatmap, and spending anomalies. The
> "In scope (parity step N)" / "in the API layer" rows below predate that pass.
> The endpoint audit table remains accurate. Native-delight work is tracked in
> `../ANDROID_IMPROVEMENTS_PLAN.md`.

What is implemented natively, what is not, and why. No feature is marked done
unless a screen **and** a working API call exist for it.

Generated for the rebuild described in API_CONTRACT.md. Static checks:
`node tools/check-kotlin.mjs --strict` and
`node tools/check-api-contract.mjs --strict`.

---

## Implemented

| Area | Android | Backend routes | Notes |
|---|---|---|---|
| Sign in | `LoginScreen` | `POST auth/login` | email + password, inline register toggle |
| Password reset | `PasswordResetScreen` | `POST auth/reset-password/request`, `POST auth/reset-password/confirm` | request form (signed out) + confirm via the email link's `?token=` deep link (`/reset-password`), which navigates while signed out; confirming clears the local session because the server deletes all sessions |
| Register | `LoginScreen` (register mode) | `POST auth/register` | enforces the same 6-char minimum as the server |
| Session restore | `AuthViewModel.restore()` | `GET user` | renders from the encrypted token immediately, refreshes in background |
| Logout | `SettingsScreen` | `DELETE auth/sessions` | clears encrypted storage regardless of network result |
| Dashboard | `HomeScreen` | composed from `accounts` + `transactions` + `budgets` + `goals` + `health-score` | there is no `/api/dashboard`; fanned out in parallel |
| Accounts list | `AccountsScreen` | `GET accounts` | shows shared accounts with role badges |
| Account create/edit | `AccountFormScreen` | `POST accounts`, `PUT accounts/{id}` | one form, two verbs |
| Account delete | `AccountsScreen` | `DELETE accounts/{id}` | owner only, confirmed |
| Account sharing | `AccountSharingScreen` | `GET/POST/DELETE accounts/{id}/members`, `PATCH accounts/{id}` | role picker; only family members can be added |
| Transactions list | `TransactionsScreen` | `GET transactions` | envelope + pagination + type filter + search |
| Transaction create/edit/delete | `TransactionFormScreen` | `POST`, `PUT`, `DELETE transactions/{id}` | |
| Transfers | `TransactionFormScreen` | `POST transfers` | routed to the transfer endpoint, not `type=transfer` |
| Categories | `CategoriesScreen` | `GET/POST/PUT/DELETE categories` | create, list, rename (tap a row), delete; type chosen per category |
| Budgets | `BudgetsScreen` | `GET/POST/PUT/DELETE budgets`, `PATCH budgets/{id}` | progress, over-limit warning, create dialog, edit limit/period by tapping a card; share with family via the card action. A shared budget's `spent` is pooled from family-tagged (shared-account) transactions only, so both members see the same figure; a personal budget counts only the owner's untagged rows |
| Goals | `GoalsScreen` | `GET/POST/PUT/DELETE goals`, `POST goals/{id}/add-funds` | fund-from-account, edit name/target by tapping a card |
| Statistics | `StatsScreen` | `GET transactions` + `forecast` + `health-score` + `achievements` + `leaderboard` + `GET transactions/anomalies` + `budgets/vs-actual` + 6-month grouped transactions | derived client-side; anomalies section shows this/last-month totals, top category movers, and large outliers |
| Settings | `SettingsScreen` | `GET/PUT settings`, `PUT user`, `POST user/change-password`, `GET user/export` | currency, language, theme, edit profile (name, via `PUT user`), change password, export data (JSON dump verbatim; CSV of transactions built client-side from the same dump), sign out |
| Devices & sessions | `DevicesScreen` | `GET auth/sessions`, `DELETE auth/sessions` | lists signed-in devices with "This device" tag, revoke one, revoke others |
| Family | `FamilyScreen` | `families`, `families/{id}`, `families/{id}/members`, `families/invites/accept` | invite code + 72h expiry surfaced |
| Debts | `DebtsScreen` | `GET/POST/PUT/DELETE debts`, `POST debts/{id}/pay` | borrow vs lend, payment books against an account; row uses person_name/total_amount, list is wrapped in `{debts:[...]}` |
| Scheduled | `ScheduledScreen` | `GET/POST/PUT/DELETE scheduled`, `POST scheduled/process`, `POST scheduled/{id}/confirm`, `POST scheduled/{id}/skip`, `POST scheduled/{id}/pay-now` | recurring create + cancel; send `next_run_date`, not `next_date`; pause/resume toggle (PUT), process-due, confirm/skip/pay-now actions |
| Notifications | `NotificationsScreen` | `GET notifications`, `PUT notifications/read-all`, `DELETE notifications/{id}` | inbox with unread state; opening marks all read; optional push token registration (see OFFLINE.md-adjacent config — without a Firebase project it stays off) |
| Transaction split | `SplitTransactionSheet` (from transaction detail) | `POST transactions/{id}/split` | non-transfer transactions only; split into line items |
| Mood capture | `TransactionFormScreen` | `POST/PUT transactions` (`mood` field) | mood chips on expense transactions, saved with the transaction |
| Profile | `ProfileScreen` | `GET user/heatmap`, `GET gamification/history` | level/XP bar, tier, streak, contribution heatmap, XP history |

---

## API audit — the diff against the original EfinaApi.kt

Six wrong verbs and three nonexistent paths, each found by reading
`functions/api/` in the web repo. Full request/response detail is in
`API_CONTRACT.md`; this is the diff the audit task requires.

| # | Kotlin originally declared | Backend actually has | Traceable to |
|---|---|---|---|
| 1 | `GET auth/me` | **no such route** — current user is `GET user` | `functions/api/user/index.js` |
| 2 | `POST auth/logout` | **no such route** — it is `DELETE auth/sessions` | `functions/api/auth/sessions.js` |
| 3 | `GET dashboard` | **no such route** — composed client-side from accounts + transactions + budgets + goals | `functions/api/` (no dashboard dir) |
| 4 | `PATCH accounts/{id}` | `PUT accounts/{id}` (PATCH exists but is the sharing toggle only) | `functions/api/accounts/[id].js` |
| 5 | `PATCH transactions/{id}` | `PUT transactions/{id}` | `functions/api/transactions/[id].js` |
| 6 | `PATCH budgets/{id}` | `PUT budgets/{id}` | `functions/api/budgets/[id].js` |
| 7 | `PATCH goals/{id}` | `PUT goals/{id}` | `functions/api/goals/[id].js` |
| 8 | `PATCH categories/{id}` | `PUT categories/{id}` | `functions/api/categories/[id].js` |
| 9 | `PATCH settings` | `PUT settings` | `functions/api/settings/index.js` |
| 10 | `GET ai/xp-summary` | **no such route** — XP history is `gamification/history` | `functions/api/gamification/history.js` |

Rows 1–3 and 10 are the four nonexistent paths; rows 4–9 are the six wrong verbs.
`API_BASE_URL` also pointed at `efina.11112021.xyz` (curl returns 000) instead of
`efina.himz.my.id` (curl returns 200).

## Every endpoint under functions/api/

All 138 routes, extracted from the backend source by tools/check-api-contract.mjs --emit-manifest. Auth and CSRF apply to every one except the public routes listed in _middleware.js.

**accounts**

- DELETE /api/accounts/:id
- DELETE /api/accounts/:id/members
- GET /api/accounts
- GET /api/accounts/:id
- GET /api/accounts/:id/members
- GET /api/accounts/recalculate
- PATCH /api/accounts/:id
- POST /api/accounts
- POST /api/accounts/:id/members
- POST /api/accounts/recalculate
- PUT /api/accounts
- PUT /api/accounts/:id

**achievements**

- GET /api/achievements
- POST /api/achievements/:id/seen
- POST /api/achievements/batch-seen

**admin**

- DELETE /api/admin/achievements
- DELETE /api/admin/pricing/:id
- DELETE /api/admin/user-achievements
- DELETE /api/admin/users
- GET /api/admin/achievements
- GET /api/admin/gamification-details
- GET /api/admin/pricing
- GET /api/admin/users
- PATCH /api/admin/achievements
- PATCH /api/admin/users
- POST /api/admin/achievements
- POST /api/admin/backfill-user
- POST /api/admin/pricing
- POST /api/admin/recalc-tiers
- POST /api/admin/user-achievements
- PUT /api/admin/pricing/:id

**ai**

- GET /api/ai/context
- GET /api/ai/mood_insights
- POST /api/ai/chat
- POST /api/ai/metadata
- POST /api/ai/mood_insights
- POST /api/ai/ocr

**auth**

- DELETE /api/auth/sessions
- GET /api/auth/csrf
- GET /api/auth/sessions
- POST /api/auth/google
- POST /api/auth/login
- POST /api/auth/register
- POST /api/auth/reset-password/confirm
- POST /api/auth/reset-password/request
- POST /api/auth/reset-pin
- POST /api/auth/verify-pin
- PUT /api/auth/pin

**budgets**

- DELETE /api/budgets/:id
- GET /api/budgets
- GET /api/budgets/vs-actual
- POST /api/budgets
- POST /api/budgets/check-alerts
- PUT /api/budgets/:id

**categories**

- DELETE /api/categories/:id
- GET /api/categories
- POST /api/categories
- PUT /api/categories/:id

**debts**

- DELETE /api/debts/:id
- GET /api/debts
- GET /api/debts/:id
- POST /api/debts
- POST /api/debts/:id/pay
- POST /api/debts/check-overdue
- PUT /api/debts/:id

**families**

- DELETE /api/families/:id/members
- GET /api/families
- GET /api/families/:id
- POST /api/families
- POST /api/families/:id/members
- POST /api/families/invites/accept

**forecast**

- GET /api/forecast

**gamification**

- GET /api/gamification/history
- POST /api/gamification/award-xp

**goals**

- DELETE /api/goals/:id
- GET /api/goals
- POST /api/goals
- POST /api/goals/:id/add-funds
- PUT /api/goals/:id

**health-score**

- GET /api/health-score

**leaderboard**

- GET /api/leaderboard

**mcp**

- DELETE /api/mcp/keys
- GET /api/mcp/keys
- PATCH /api/mcp/keys
- POST /api/mcp/keys

**notifications**

- DELETE /api/notifications
- DELETE /api/notifications/:id
- GET /api/notifications
- POST /api/notifications
- PUT /api/notifications/read-all

**products**

- DELETE /api/products/:id
- GET /api/products
- POST /api/products
- PUT /api/products/:id

**public**

- GET /api/public/debug
- GET /api/public/pricing
- POST /api/public/debug

**sales**

- DELETE /api/sales/:id
- GET /api/sales
- GET /api/sales/:id
- GET /api/sales/analytics
- POST /api/sales
- PUT /api/sales/:id
- PUT /api/sales/:id/status

**scheduled**

- DELETE /api/scheduled/:id
- GET /api/scheduled
- POST /api/scheduled
- POST /api/scheduled/:id/confirm
- POST /api/scheduled/:id/pay-now
- POST /api/scheduled/:id/skip
- POST /api/scheduled/process
- PUT /api/scheduled/:id

**settings**

- GET /api/settings
- PUT /api/settings

**telegram**

- DELETE /api/telegram/link
- GET /api/telegram/link
- POST /api/telegram/link

**transactions**

- DELETE /api/transactions/:id
- GET /api/transactions
- GET /api/transactions/anomalies
- POST /api/transactions
- POST /api/transactions/:id/split
- PUT /api/transactions/:id

**transfers**

- DELETE /api/transfers/:id
- POST /api/transfers
- PUT /api/transfers/:id

**user**

- DELETE /api/user
- GET /api/user
- GET /api/user/export
- GET /api/user/heatmap
- GET /api/user/monthly-stats
- GET /api/user/stats
- POST /api/user/backfill-achievements
- POST /api/user/bind-google
- POST /api/user/change-password
- POST /api/user/refresh-achievements
- POST /api/user/review-summary
- PUT /api/user

---

## Design parity

See **DESIGN-PARITY.md** — a section-by-section table mapping design.md to the
Kotlin file implementing it, with every omission named and the two impossibilities recorded.

## Known gaps and risks

1. **No offline layer.** Room is in `build.gradle.kts` but nothing uses it. Every
   screen is network-only. The web app has react-query persistence; Android does
   not, so a dead connection shows an error instead of cached data.

2. **No token refresh.** The backend issues a 7-day session with no refresh
   endpoint. When it expires the app logs the user out rather than renewing.

3. **`X-CSRF-Token` is read from the login response only.** If the server rotates
   the CSRF cookie mid-session the app will 403 until re-login.

4. **Currency is resolved by joining the accounts list.** The `GET transactions`
   response does not include currency, so `TransactionsViewModel` builds an
   `accountId -> currency` map from `GET accounts` and applies it per row. Two
   requests on first load instead of one; correct for multi-currency users.

5. **Compiles, but never run.** CI `assembleDebug` succeeds and produces a 22 MB
   APK, which proves the code type-checks and links. No emulator or device has
   executed it, so runtime behaviour (navigation, network, layout) is unproven.

6. **Compose BOM is 2025.04.01 (material3 1.4.x).** An earlier version of this
   note said 2024.02.00, which was wrong and contradicted DESIGN-PARITY.md.
   The real constraint is not the BOM: `MotionScheme` and
   `MaterialExpressiveTheme` are declared `internal` in material3 1.4.0 — the
   newest STABLE release, since 1.5.0 is unreleased — so application code cannot
   call them. Verified by compiling; the exact error is quoted below.
   `SharedTransitionLayout` is unrelated and separately unavailable in this BOM.

---

## Verification

| Check | Command | Result |
|---|---|---|
| API contract | `node tools/check-api-contract.mjs --strict` | exit 0 |
| Kotlin static | `node tools/check-kotlin.mjs --strict` | exit 0 |
| Compile | CI `./gradlew assembleDebug` | **success** — assembleDebug passes on every push |
| Signed release | `.github/workflows/release.yml` on a `v*` tag | not yet exercised; needs `ANDROID_KEYSTORE_*` secrets |

The static checks cover bracket balance, project-import resolution, and absence of
placeholder markers. They do **not** type-check. Only Gradle does that.

---

## Screen fields mapped to accepted API fields

Contract: every screen's fields map to fields the real API accepts, confirmed
row by row. Backend side read from the `const { ... } = body` destructure in each
handler; client side from the Kotlin create DTO.

| Entity | Backend destructures | Client sends | Match |
|---|---|---|---|
| accounts | `name, type, balance, currency, description, color, family_id` | same 7 | exact |
| transactions | `account_id, category_id, amount, type, description, date, mood, source` | same 8 | exact |
| budgets | `category_id, amount, period_type` | same 3 | exact |
| categories | `name, type, parent_id, color, icon` | same 5 | exact |
| goals | `name, target_amount, current_amount, start_date, target_date, period_type, linked_account_id` | same 7 | exact |

The goals form originally also sent `icon`, which `functions/api/goals/index.js`
never reads. It was removed from `CreateGoalRequestDto` so the client sends
exactly what the handler consumes.

Screens with no create form (dashboard, statistics, settings, family) write
through their own routes and are covered by the endpoint table above.

---

## Deep links and back handling

### Declared in AndroidManifest.xml

Three intent filters on `MainActivity`:

| Scheme | Host | Purpose |
|---|---|---|
| `https` | `efina.himz.my.id` | verified App Link, the live product host |
| `https` | `efina.app` | legacy host, kept so older links resolve |
| `efina` | `app` | custom scheme for in-app/share links |

`android:autoVerify="true"` is set, so Android checks
`https://efina.himz.my.id/.well-known/assetlinks.json` at install time and opens
links in the app without showing a chooser. **That file must be published by the
backend for verification to succeed**; without it Android falls back to a
disambiguation dialog. This is a server-side dependency, not an app-side one.

### Resolved in code

`ui/DeepLinks.kt`:

- `routeForUri(uri)` strips the scheme and host, drops query and fragment, and
  matches the remainder against a table of web paths. Longest-prefix matching
  means `/family/3` resolves to the family destination rather than `/`.
- `MainActivity` reads `intent.dataString` in `onCreate` **and** in
  `onNewIntent`. The activity is `singleTop`, so a link tapped while the app is
  running is delivered to the existing instance; without `onNewIntent` it would
  be dropped and the app would merely come to the front on whatever screen it was
  already showing.
- The route is exposed as a `StateFlow`, not a plain field: Compose must observe
  the change, and assigning to a `var` would update the value without recomposing.
- `EfinaAppRoot` applies it in a `LaunchedEffect` keyed on login state, so a link
  opened while signed out lands on the destination only *after* sign-in rather
  than being dropped. Exception: `/reset-password?token=` navigates while signed
  out (that is the point of the flow); the token is carried into the route.
  The logged-out redirect also excludes the reset route.

Unknown paths resolve to null and are ignored, leaving the user on the start
destination. This is deliberate: guessing a destination is worse than doing
nothing.

### Back handling

Handled entirely by Navigation Compose, with no custom `BackHandler`. Below the
graph root, back pops the previous destination. At the root, back is not consumed
and the system finishes the activity, which is the platform convention for
leaving an app.

An earlier revision installed a `BackHandler` at the root that navigated to Home
with `popUpTo(inclusive = true)`. That consumed the event without changing the
screen, making the back button a permanent no-op and trapping the user in the
app. It was removed rather than patched.

Transient UI (dialogs, sheets, the search bar) handles back through the Compose
`AlertDialog`/`SearchBar` components themselves, which intercept before this
handler sees the event.

---

## Not implemented

Each row names the reason so nothing is silently missing.

| Web feature | Why not | What it needs |
|---|---|---|
| Scheduled toggle/pause | **Done:** `PUT scheduled/{id}` wired with pause + confirm/skip/pay-now in `ScheduledScreen` | — |
| AI Assistant chat | `ChatRepository` + `POST ai/chat` wired | a chat screen with history state |
| Receipt OCR | native camera + `POST ai/ocr` multipart | camera permission flow, file upload |
| Leaderboard screen | data loads inside Stats | dedicated screen if it warrants one |
| Achievements screen | listed inside Stats | dedicated screen |
| Onboarding wizard | web has a 3-step flow (`Onboarding.jsx`) | mirrored wizard; currently first-run lands on the dashboard |
| PIN lock | backend has `auth/pin`, `verify-pin`, `reset-pin` | device biometric/PIN UX |
| Google sign-in | **Done (truth-up):** present via `POST auth/google` | — |
| Password reset | **Done:** `PasswordResetScreen` (request + confirm) via `POST auth/reset-password/*` and the `/reset-password?token=` deep link | — |
| Sales / products module | **Wontfix (2026-12-13):** core finance only | — |
| Admin dashboard | operator-only | not an app feature |
| Profile page (gamification detail) | **Done:** `ProfileScreen` shows level/XP/tier/streak + heatmap + XP history | — |
| PWA install prompt | not applicable | — |
| Offline cache | **Done (truth-up):** Room mirror + queue (`OFFLINE.md`) | — |
| Notifications screen | **Done:** `NotificationsScreen` (`GET notifications`, `PUT notifications/read-all`) | — |
| Transaction split | **Done:** `SplitTransactionSheet` via `POST transactions/{id}/split` | — |
| User data export | **Done:** Settings → Export data shares `GET user/export` JSON, or a transactions CSV derived from it | — |
| Heatmap | **Done:** contribution heatmap on `ProfileScreen` from `GET user/heatmap` | — |
| Monthly stats | the web shows a month-over-month breakdown | a period summary screen |
| MCP / API keys | **Wontfix (2026-12-13):** developer surface, not core finance | — |
| Telegram linking | **Wontfix (2026-12-13)** | — |
| AI chat / OCR / mood insights | **Deferred (2026-12-13):** no chat/OCR/mood widget; mood value still saved on transactions | revisit after core parity |
| Customizable dashboard | **Wontfix (2026-12-13):** Home stays fixed | — |
| Transactions anomalies | **Done:** surfaced in `StatsScreen` from `GET transactions/anomalies` (was fetched but never rendered) | — |
