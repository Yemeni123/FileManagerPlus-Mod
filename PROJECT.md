# File Manager Plus — multi-window upgrade

Status: planning only; no modified APK yet.

Input: original filtered APK, renamed `input.apk` without modifying bytes. SHA-256: `3203f69c2563fdfd3830fb8fab22168d29d19af756e732dcaf3ed504c03a9c91` (24,310,652 bytes).

Requirements: split view, independent folder tabs, floating windows; independent persistent toggles; disabling all restores original UI. No root. Preserve all existing restrictions, including in every new window and navigation path. Do not release until regression checks pass. Prefer reuse of existing restricted navigation and file-opening handlers; do not implement alternate unrestricted handlers. Original APK must be supplied before analysis. A new signature may require a separate installation or uninstall of the original; do not assume compatibility.
