# File Manager Plus — multi-window upgrade

Status: planning only; no modified APK yet.

Input: `חסימת וידאו ותצוגת אינטרנט.apk` from the repository, Git blob `856e9521674ef89e0d4c00ee0d8f609eaec75a50` (24,310,652 bytes). This replaces the earlier baseline. Preserve the existing home-screen Videos icon and its existing playback block exactly as supplied. No changes to other restrictions or existing functionality.

Requirements: split view, independent folder tabs, floating windows; independent persistent toggles; disabling all restores original UI. No root. Preserve all existing restrictions, including in every new window and navigation path. Do not release until regression checks pass. Prefer reuse of existing restricted navigation and file-opening handlers; do not implement alternate unrestricted handlers. Original APK is now present; inspection is pending. A new signature may require a separate installation or uninstall of the original; do not assume compatibility.

Additional acceptance criteria: preserve all original icon dimensions, spacing and existing UI. Install alongside original without uninstalling it; use distinct application ID if original signing key is unavailable, checking provider authorities and permissions for collisions. Do not alter original app or data. Test all new modes and toggles on small screens. Inspection run 48717904548 succeeded; implementation and device tests remain pending.

Launcher icon exception: user requests a small visual distinction for the modified app. Keep the original launcher icon artwork, dimensions, adaptive icon mask and padding; add only a small plus badge in a corner to distinguish it from the installed original. Do not change any in-app icons, their dimensions, or other UI. Implementation pending.
