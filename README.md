# BananaHealth

> **BananaHealth is made by the lead maintainer of [BananaOS](https://github.com/Bananalinux/BananaLinux).** It is a separate personal project, not part of BananaOS, and does not have BananaOS Official app status. It is not affiliated with Anbernic or any storage maker. Please [report problems here](https://github.com/jesussaves-dev/BananaHealth/issues).

BananaHealth is an open-source, read-only NAND storage health diagnostic utility for Android handhelds. It shows what the internal storage chip reports about its own health.

![Health page on an RG DDS: chip details, and wear gauges for the main flash and the WriteBooster cache](docs/screenshots/health.png)

## Features

- Shows the chip's maker, model, capacity, specification, manufacturing date and firmware.
- Shows life estimates A and B, WriteBooster life and spare blocks (pre-EOL).
- Shows writes, command errors and timeouts since boot, and Android's record of recent writes.
- Shows the raw value beside every decoded one.
- Keeps zero, undefined, unsupported, blocked and unavailable apart.
- Shows wear as the 10% band the chip reports, never as an exact percentage.
- Works offline. It requests no Android permissions, so it has no internet access.
- Reads only. It has no benchmarks, repairs or settings to change.
- Works with a controller or by touch, on either screen of a dual-screen handheld.

| | |
|---|---|
| ![Details page: chip values with raw codes](docs/screenshots/details.png) | ![Details page: health values with raw codes](docs/screenshots/details-health.png) |
| ![Explanation shown before root is used](docs/screenshots/root-prompt.png) | ![Report page with copy and save buttons](docs/screenshots/report.png) |

These screenshots were taken on an RG DDS. The Android status bar is cropped out.

## Install

1. Download `BananaHealth-0.1.2.apk` from the [releases page](https://github.com/jesussaves-dev/BananaHealth/releases).
2. Compare its SHA-256 with the `.sha256` file beside it. On a computer with both files in one folder: `sha256sum -c BananaHealth-0.1.2.apk.sha256`
3. Open the APK on your device. Android may ask you to allow installs from your browser or file manager.

Android 8.0 or later is required. The release is signed with the certificate whose SHA-256 is `fc40dd9a56a0862cc14344e7db1e855da604fd7e4bf8da28b3a518b83657083d`.

## Supported hardware

| Hardware | Status |
|---|---|
| RG DDS, UFS 4.0, Android 16 | Tested with Magisk root |
| Other devices with UFS storage | Should work with root, not tested |
| Devices with eMMC storage | Tested with synthetic data only, never on a physical eMMC chip |
| SD cards, USB drives, NVMe | Not supported |

What appears depends on what the chip, kernel and Android version expose. The raw descriptor check needs a 64-bit ARM device.

## What it cannot tell you

BananaHealth cannot tell you whether storage is new, used or recycled. The values come from the chip's own firmware, each maker uses its own formula, and prior use is unknown. A manufacturing date earlier than the device's, or a wear band above the lowest, is not proof of earlier use. [docs/METHODOLOGY.md](docs/METHODOLOGY.md) explains why.

## Root

The app first reads as a normal app. Many devices, including the RG DDS, hide the chip from normal apps. **Read with root** then explains what will happen, and your root manager decides. BananaHealth does not root anything, change SELinux or remember your choice.

Rooting is optional and carries risk. RG DDS owners who need root access can look at [Taproot](https://github.com/jesussaves-dev/Taproot), a separate open-source project. Check there which firmware versions it supports.

## Controls

| Control | Action |
|---|---|
| L1 / R1 | Change page |
| D-pad | Move |
| A | Select; on a value, explain it |
| B | Close or go back |

Touch works everywhere too.

## Reports

**Copy for Discord** makes a short summary. **Copy full report** and **Save as a file** give every value with its raw form and source. Reports contain the device model, Android version and date. They leave out serial numbers, device identifiers, app names and personal data. The Report page shows the whole text before you share it.

## Build

You need JDK 17 or newer, Gradle 9.9.3 and Android SDK platform 36. The project has no Gradle wrapper and no runtime dependencies.

```sh
export ANDROID_HOME=/path/to/Android/Sdk
gradle testDebugUnitTest assembleRelease
```

The APK is `app/build/outputs/apk/release/app-release.apk`. Local builds are signed with your own debug key, so your file will differ from someone else's in its signature. Published releases use a key that is not in this repository. `app/build.gradle.kts` shows the two environment variables that select one.

The small arm64 helper is checked in so that the app builds without a cross compiler. To rebuild it with `aarch64-linux-gnu-gcc`:

```sh
sh native/build.sh
```

It prints the SHA-256. The checked-in file is `f827f37d33cbf65970d2595f00cf39384e59ebb4c1f10c7b0ef9b84b4cdb255a`. A different compiler version may give a different file.

## Files

| Path | Content |
|---|---|
| `app/src/main/assets/collect.sh` | Every command the app runs |
| `native/bananaufs.c` | Read-only UFS descriptor reader |
| `app/src/main/java/org/bananahealth/core/` | UFS and eMMC backends, decoding, reports |
| `docs/METHODOLOGY.md` | What is read, how it is decoded, limits |
| `docs/TEST-RESULTS.md` | What was tested, and what was not |
| `CHANGELOG.md` | What changed in each version |

## AI-assisted development

BananaHealth was developed with substantial AI assistance. Anthropic's Claude wrote most of the code, tests and documentation in a coding agent, directed by the maintainer. The readings were compared with a separate storage audit of the same RG DDS, which was also AI-assisted. No independent human expert has reviewed the project. [docs/TEST-RESULTS.md](docs/TEST-RESULTS.md) lists what was tested. The scripts are short and commented so that you can check them yourself.

## Support

BananaHealth is free. If it helps you, you can support its developer, who also leads BananaOS, at [ko-fi.com/bananaos](https://ko-fi.com/bananaos).

## Licences and credits

BananaHealth is under the [MIT licence](LICENSE). Third-party licence texts are in `licenses/` and in the APK.

- The 0.1.2 corrections came from comparing BananaHealth with [FlashScope](https://github.com/retro-citizen/FlashScope) by retro-citizen, which already handled several of these cases correctly. No FlashScope code is used. FlashScope's author was not involved in the comparison and has not endorsed BananaHealth.
- The look follows the [BananaOS](https://github.com/Bananalinux/BananaLinux) graphical profile, MIT, by JorreFog and the Banana contributors.
- Pixelify Sans (a modified build) and Inter are under the SIL Open Font License 1.1.
- `native/scsi_bsg_ufs.h` is a Linux user-space header, GPL-2.0 with the Linux syscall note.
