# File Manager Plus — multi-window upgrade

Status: planning only; no modified APK yet.

Input: `חסימת וידאו ותצוגת אינטרנט.apk` from the repository, Git blob `856e9521674ef89e0d4c00ee0d8f609eaec75a50` (24,310,652 bytes). This replaces the earlier baseline. Preserve the existing home-screen Videos icon and its existing playback block exactly as supplied. No changes to other restrictions or existing functionality.

Requirements: split view, independent folder tabs, floating windows; independent persistent toggles; disabling all restores original UI. No root. Preserve all existing restrictions, including in every new window and navigation path. Do not release until regression checks pass. Prefer reuse of existing restricted navigation and file-opening handlers; do not implement alternate unrestricted handlers. Original APK is now present; inspection is pending. A new signature may require a separate installation or uninstall of the original; do not assume compatibility.
