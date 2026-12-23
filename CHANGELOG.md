# Changelog

## 0.1.2

Released on 23 December 2026.

### Fixed

- The summary now says when it is incomplete and names the missing values. Before, it could describe the wear level without saying that an estimate was missing, undefined or reserved.
- On eMMC, the last spare-block stage is now called "Urgent", as in the eMMC standard. It was called "Critical: 90% is used", which is the UFS wording. The eMMC standard gives no percentage.
- On eMMC, a single life value is now reported as malformed. Before, it was shown as both estimate A and estimate B.
- UFS version codes with invalid digits are now reported as malformed. Before, `0x04A0` was shown as "UFS 4.10".
- The raw descriptor check no longer claims that agreement proves the decoding right. Agreement shows that the raw values were read correctly.

The eMMC fixes were tested with synthetic data only. They have not been validated on physical eMMC hardware.

### Unchanged

- The values shown for the RG DDS are the same as in 0.1.1. None of these faults affected them.
- The commands the app runs and its permissions are unchanged.

### Credit

These faults were found by comparing BananaHealth with [FlashScope](https://github.com/retro-citizen/FlashScope) by retro-citizen. FlashScope already warned about missing values, used the correct eMMC term, and rejected single eMMC life values and invalid version codes. The fixes were written separately and use no FlashScope code.

## 0.1.1

- Corrected the About section, which wrongly said that the app is not made by a BananaOS developer.

## 0.1

- First release.
