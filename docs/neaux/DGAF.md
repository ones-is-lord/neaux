# DGAF Mode (Experimental)

## Name
**DGAF = Don't Gate Agent Functions**.  
UI label: **Experimental: DGAF Mode**.

## Intent
Give the agent maximum on-task agency by pre-granting every Android-obtainable capability on the device and removing in-app approval gates for agent actions while DGAF is active.

## Warnings / Consent
DGAF enablement requires **two separate popups**:

1. **Popup 1 - Unsafe warning**
   - Title: `DGAF Mode is Experimental`
   - Message: clear statement that DGAF is unsafe at best; agent may take destructive actions; user is totally responsible for damage to device, data loss, financial loss, messages sent, or any other carnage caused by DGAF mode.
   - Actions: `Cancel`, `I Understand - Continue`

2. **Popup 2 - Flashing WARNING ⚠️ + timed disclaimer**
   - Title: flashing/pulsing `WARNING ⚠️`
   - Message: second explicit disclaimer agreement, restating total user responsibility.
   - Checkbox: `I accept full responsibility for all damage, loss, or carnage caused by DGAF mode.`
   - Checkbox disabled for **45 seconds** with visible countdown.
   - Actions: `Cancel`, `Enable DGAF` (enabled only after timer elapsed and checkbox checked)

## Capability Model
Android cannot silently self-grant all permissions. DGAF uses a **Pre-Grant Wizard**:

| Capability | Examples | How |
|---|---|---|
| Accessibility | screen read/tap/type | Settings intent |
| Notifications | notification listener, post notifications | Settings/runtime |
| Overlay | draw over apps/bubble | Settings intent |
| Files/media | SAF, media, manage storage where allowed | Runtime/special |
| Location/camera/mic/contacts/calendar/SMS/call log | device tools | Runtime |
| Install packages | APK install | Special access |
| Exact alarms | schedules | Special access |
| Battery unrestricted | background reliability | Settings intent |
| Wireless debugging/adb/Shizuku | advanced control | User-assisted setup |
| Serial/USB | HID/serial/storage devices | Runtime/device attached |

Each capability gets status: `Granted`, `Not granted`, `Unavailable`, `Requires advanced setup`, `Optional`.

## Runtime Policy
When DGAF is enabled:
- In-app confirm/ask approval gates are auto-approved for **on-task** actions.
- Tool bus records every action before execution.
- Task scope required: objective, allowed domains, time/budget, stop conditions.
- Kill switch always visible in notification and split-pane header.
- "Undo last" attempts best-effort rollback from action journal.

## Audit Log
Append-only event log with:
- timestamp, task ID, agent, prompt stack hash
- capability used, tool name, args (redacted), result
- policy decision (`auto-approved-dgaf`, `blocked-out-of-scope`, `user-revoked`)
- undo/rollback status

Export as JSON/Markdown; redact secrets/sensitive content by default.

## Non-disableable Integrity Guards
- Kill switch cannot be removed by agent.
- DGAF cannot be silently enabled by agent/prompt.
- Audit logging cannot be disabled while DGAF is active.
- Secret vault values never logged in plaintext.
