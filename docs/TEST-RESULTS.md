# Test results

Version 0.1.1, tested on 23 December 2026. It differs from 0.1 only in its version number and About text.

## Automated tests

`gradle testDebugUnitTest`: 18 tests, 0 failures, 0 skipped.

- Saved RG DDS readings decode to the audited values, from sysfs and from raw descriptors.
- Every life and pre-EOL code, including undefined and reserved ones.
- Invalid dates and versions, short or damaged descriptors, garbage and cut-off output.
- WriteBooster marked unsupported when the chip's feature bit is clear.
- eMMC from sysfs, from the extended register alone, and with old or broken data.
- Devices with hidden or unsupported storage.
- No wear level produces a claim about origin.
- Exports contain no identifiers, and the Discord text stays under 2,000 characters.
- The script contains no write commands or identifier reads. The app requests no permissions.

## RG DDS, Android 16, rooted with Magisk

| Value | Audit | BananaHealth |
|---|---|---|
| Chip | Samsung KLUEG4RHHD-B0G1 | Same |
| Firmware | 1401 | Same |
| Specification | `0x0400`, UFS 4.0 | Same |
| Manufacturing date | `0x0423`, April 2023 | Same |
| Raw capacity | `0x1DCBC000`, 255.9 GB | Same |
| Life A / B | `0x01` / `0x01`, 0–10% | Same |
| WriteBooster life | `0x02`, 10–20% | Same |
| Pre-EOL | `0x01`, normal | Same |
| Health descriptor | 45 bytes | Same bytes |

The app's own comparison of sysfs with raw descriptors agreed on 9 of 9 values.

| Check | Result |
|---|---|
| Without root | Android hides the chip; the app says so and offers root |
| Root refused | Clear message, unprivileged view kept, no crash |
| Root allowed | All values read |
| Controller | Simulated D-pad, A, B, L1 and R1 key presses work |
| Both screens | Layout fits 1200×720 and 960×720 |
| Dark and light mode | Both readable |
| Save as a file | File matched the on-screen report except for the live boot write counter |
| Copy for Discord, Copy full report | Both reached the clipboard |
| Privacy | Chip serial and ADB serial absent from the on-screen report and the saved file |

## Build

- Version 0.1.1 was installed over 0.1 on the RG DDS. It kept its Magisk permission, read the chip with root and showed the corrected About text.
- First start and root refusal were tested with the release-signed 0.1. The other device checks above used debug-signed builds of the 0.1 app code.
- Two clean builds of the same source on the same machine gave identical APKs.
- Rebuilding the helper gave the same SHA-256.

## Not tested

- eMMC on a real device. Only synthetic data was used.
- Unsupported hardware on a real device. Only synthetic data was used.
- UFS devices other than the RG DDS.
- Root managers other than Magisk.
- Android versions other than 16. The app allows Android 8.0 and later.
- Physical controller buttons. Key presses were sent through ADB.
- Builds on another machine.
