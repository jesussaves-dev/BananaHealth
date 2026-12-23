# Test results

Version 0.1.2, tested on 23 December 2026. Checks carried over from earlier versions are marked.

## Automated tests

`gradle testDebugUnitTest`: 20 tests, 0 failures, 0 skipped.

- Saved RG DDS readings decode to the audited values, from sysfs and from raw descriptors.
- Every life and pre-EOL code, including undefined and reserved ones.
- Invalid dates and versions, short or damaged descriptors, garbage and cut-off output.
- WriteBooster marked unsupported when the chip's feature bit is clear.
- eMMC from sysfs, from the extended register alone, and with old or broken data.
- Each standard's own name for the last spare-block stage: "Critical" on UFS, "Urgent" on eMMC.
- A single eMMC life value and invalid UFS version digits reported as malformed.
- The summary names every missing, undefined or reserved health value.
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

The Health and Details pages show the same text as in 0.1.1. In the report, only the version number and two write counters that change over time differ.

| Check in 0.1.2 | Result |
|---|---|
| Installed over 0.1.1 | Same signing certificate, app ID and first-install date |
| Magisk permission | Kept; the chip was read without a new grant |
| Save as a file, Copy for Discord, Copy full report | All three exported. No chip serial, ADB serial, Android ID or Wi-Fi address found in them |
| Missing value | A test build with saved RG DDS readings and estimate B set to `0x00` showed "Undefined" and "This picture is incomplete. No usable value for: estimate B." |
| eMMC wording | A test build with synthetic data showed "Urgent" on the spare-block gauge, lit and unlit |

The two test builds used a separate app ID, needed no root and were removed afterwards. The upgrade and export checks used an earlier 0.1.2 build. The final APK differs from it only in the unlit eMMC gauge label. It was installed over that build, kept the Magisk permission and read the same values.

| Check in 0.1 or 0.1.1, not repeated | Result |
|---|---|
| Without root | Android hides the chip; the app says so and offers root |
| Root refused | Clear message, unprivileged view kept, no crash |
| Root allowed | All values read |
| Controller | Simulated D-pad, A, B, L1 and R1 key presses work |
| Both screens | Layout fits 1200×720 and 960×720 |
| Dark and light mode | Both readable |

## Build

- Version 0.1.1 was installed over 0.1 on the RG DDS. It kept its Magisk permission, read the chip with root and showed the corrected About text.
- First start and root refusal were tested with the release-signed 0.1. The other device checks above used debug-signed builds of the 0.1 app code.
- Two clean builds of the 0.1.2 source on the same machine gave identical APKs.
- The helper and the read script are byte-identical to 0.1.1.

## Not tested

- eMMC on a real device. The eMMC fixes in 0.1.2 were tested with synthetic data only and are not validated on physical eMMC hardware.
- Unsupported hardware on a real device. Only synthetic data was used.
- UFS devices other than the RG DDS.
- Root managers other than Magisk.
- Android versions other than 16. The app allows Android 8.0 and later.
- Physical controller buttons. Key presses were sent through ADB.
- Builds on another machine.
