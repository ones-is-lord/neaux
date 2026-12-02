---
name: android-ui-debug
description: Diagnose an Android screen before tapping: read the hierarchy, identify the real control, and verify the result.
---

# Android UI debug

Use this skill when a tap or type on the phone does not do what the user expects.

1. Read the screen and list the visible controls with their labels and bounds.
2. Find the control that owns the action. Prefer a labelled button over a coordinate tap.
3. Check for overlays, permission dialogs, loading states and disabled controls.
4. Act once, then read the screen again. A changed screen is the only proof the action worked.
5. If the screen did not change, stop and report what you saw. Do not tap repeatedly.

Keep the report short: what you saw, what you tapped, what changed.
