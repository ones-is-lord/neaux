# DGAF Mode

**DGAF = Don't Gate Agent Functions.** It is an explicit opt-in, experimental mode. The UI labels it
`Experimental: DGAF Mode`.

## What DGAF does today

- Records that the user accepted two warnings and a 45-second lock.
- Stores an optional task objective, allowed domains, stop conditions and a time budget.
- Shows which Android capabilities the user has granted, with a shortcut to the relevant Android setting.
- Adds a DGAF block to the composed prompt so the agent knows the current scope.
- Writes a hash-chained audit entry for enable, pause, resume, kill and scope changes.

## What DGAF does not do yet

DGAF does **not** grant Android permissions by itself, and it does **not** yet bypass the runtime approval path.
The code-level policy hook that would auto-approve on-task actions is still open. Treat DGAF as an experimental
scope-and-audit layer, not a security boundary. The agent's normal tool approvals still apply.

## Consent flow

1. **Warning one** explains that DGAF is unsafe, the agent may take destructive actions, and the user accepts
   responsibility for damage, data loss, financial loss, messages sent or other harm. Actions: `Cancel`,
   `I Understand - Continue`.
2. **Warning two** shows a pulsing `WARNING` and a second disclaimer. The acknowledgement checkbox is locked for
   45 seconds with a visible countdown. `ENABLE DGAF` stays disabled until the timer expires and the box is checked.
3. `DgafManager.enable(context, true)` refuses to enable without that explicit consent flag.

## State

`DgafManager` stores state in the `neaux` SharedPreferences file:

| Key | Meaning |
|---|---|
| `dgaf_enabled` | Opt-in switch |
| `dgaf_paused` | Kill-switch pause |
| `dgaf_enabled_at` | Enable timestamp |
| `dgaf_scope_objective` | Task objective |
| `dgaf_scope_domains` | Allowed domains, comma or space separated |
| `dgaf_scope_stop` | Stop conditions |
| `dgaf_scope_budget` | Budget in minutes; 0 means no budget |

`isActive()` means enabled and not paused. `onTask(context, domain)` returns true only when DGAF is active, the
objective is non-empty, the allow-list is non-empty and the domain matches. No runtime caller uses it yet.

## Capability readiness

Android never lets an app grant itself special access. The DGAF screen reports the real state and opens the
relevant setting where Android requires user action.

| Capability | Check | How |
|---|---|---|
| Accessibility | enabled accessibility service | Settings intent |
| Notifications | `areNotificationsEnabled()` | Runtime |
| Notification listener | enabled listener list | Settings intent |
| Overlay | `Settings.canDrawOverlays()` | Settings intent |
| Install packages | `canRequestPackageInstalls()` | Special access |
| Exact alarms | `canScheduleExactAlarms()` | Special access |
| Battery unrestricted | `isIgnoringBatteryOptimizations()` | Settings intent |
| Camera, microphone, location, contacts, calendar, SMS | runtime permission check | Runtime |
| Manage all files | `Environment.isExternalStorageManager()` | Special access |
| Wireless debugging / adb / Shizuku | no automatic check | User-assisted setup |
| USB / serial | no automatic check | Device attached |

Statuses: `Granted`, `Not granted`, `Unavailable`, `Requires advanced setup`, `Optional`.

## Audit chain

Each entry is one JSON line in `files/neaux/dgaf/audit.jsonl`:

```json
{"seq":1,"ts":"...","event":"enabled","detail":"user accepted the two warnings","prev":"","scope":"<sha256>","hash":"<sha256>"}
```

`hash` covers `seq|ts|event|detail|prev|scope`. `verify()` recomputes each hash and checks that every `prev` matches
the previous entry. The DGAF screen shows the chain status and can export the raw log. The console log is separate
and can be cleared without touching the audit chain.

## Safe use

- Use DGAF only on a device you control and can reset.
- Keep a task objective and a narrow domain allow-list.
- Use the kill switch if the agent does anything unexpected.
- Do not rely on DGAF for security. It is not a substitute for Android permissions, backups or review.
