# Diagnostic methodology

## Collection

One fixed script, [`collect.sh`](../app/src/main/assets/collect.sh), does all reading.

1. At start, the app runs it as the normal app user.
2. If you choose **Read with root** and then **Continue**, the app runs the same text once through `su`.

The script takes no input from the user or the network. Each value is recorded with an outcome: read, permission denied, absent, rejected by the chip or kernel, or error. A final marker proves that the script finished. Without it, the app says the reading stopped early and draws no conclusions.

### Commands and sources

| Source | Command | Root |
|---|---|---|
| UFS descriptors and attributes | `cat` on `ufshcd` sysfs files | Usually |
| eMMC values | `cat` on `/sys/class/mmc_host` files | Usually |
| eMMC extended register | `cat` on debugfs `ext_csd`, only if debugfs is already mounted | Yes |
| Raw UFS descriptors | `libbananaufs.so /dev/ufs-bsg0` | Yes |
| Writes, errors and timeouts since boot | `cat` on block and SCSI counters | Usually |
| Recent write history | `dumpsys storaged`, summed at once by `awk` | Yes |
| Storage type hint | `getprop ro.boot.bootdevice` | No |

The helper sends only the UFS standard read query with opcode READ DESCRIPTOR, and only for the device, geometry and health descriptors. It accepts no opcode, descriptor or address from its caller.

### Never read or done

- Serial numbers, the eMMC CID and SCSI identity pages.
- `purge_status`, because reading it can reset a finished purge result.
- Vendor commands without public documentation.
- Writes to storage, benchmarks, mounts, SELinux changes or firmware changes.

`dumpsys storaged` lists app names. The script adds up the numbers and discards the names before the app receives anything.

## Decoding

### UFS

| Value | Rule |
|---|---|
| Life estimates A and B, WriteBooster life | `01`–`0A`: ten 10% bands. `0B`: past rated life. `00`: undefined. Others: reserved |
| Pre-EOL (spare blocks) | `00`: undefined. `01`: normal. `02`: warning, 80% of reserved blocks used. `03`: critical, 90%. Others: reserved |
| Manufacturing date | Two BCD bytes, month then year. `0423` is April 2023 |
| Capacity | `qTotalRawDeviceCapacity` × 512 bytes, shown in decimal GB |
| Specification | BCD. High byte is the major version, the next digit is the minor version |
| WriteBooster support | Bit 8 of the extended feature field. When clear, WriteBooster life is unsupported |

When both sources are present, the app compares sysfs with the raw descriptors and reports how many values agree. Both come from the same chip firmware, so agreement rules out a decoding error in one path. It does not verify the firmware's claims.

### eMMC

| Value | Rule |
|---|---|
| Life estimates A and B | Same codes as UFS; eMMC 5.0 and later. The kernel prints them as a pair, and anything else is malformed |
| Pre-EOL (spare blocks) | Same codes as UFS, but `03` is called urgent and has no stated percentage (JESD84-B51, table 105) |
| Version | `EXT_CSD_REV`: 7 is 5.0, 8 is 5.1 |
| Manufacturing date | As printed by the Linux kernel. eMMC stores the year in 4 bits, so the kernel infers the decade |
| Capacity | Sector count × 512 bytes |

UFS and eMMC have separate backends. eMMC has no WriteBooster value.

### Maker's private bytes

UFS health descriptor bytes `05h`–`24h` belong to the maker and have no public definition. The app does not interpret them. If they are all zero, the report says so and calls them undefined. If they are not, the report withholds them, because their content is unknown and could include identifiers.

### Missing values

| Shown | Meaning |
|---|---|
| Zero | The chip counted, and the answer is none |
| Undefined | The chip answered, but gives no information |
| Unsupported | This chip or kernel does not have the field |
| Needs root | Android blocks the field for normal apps |
| Unavailable | No standard field was found for this |
| Reserved code | The chip answered with a code the standard does not define |

Total data written, erase cycles, power-on hours and bad block count are shown as unavailable. The app does not estimate them.

## Limits of interpretation

- **Self-reported.** Another app can only repeat what the firmware says.
- **Bands.** `01` means 0–10%, not 0%. A chip can take a lot of writes before it leaves the lowest band.
- **Maker formulas.** The method behind the life estimates is vendor specific, so chips from different makers are not directly comparable.
- **WriteBooster.** The cache has its own rated life. In the mode that shares space with user data, normal writes also count against it. A higher band than the main flash has several possible causes, including earlier use, factory testing and the maker's way of counting.
- **Dates.** A chip is often made months or years before the device. The date says nothing about use.
- **History.** Boot counters restart with the device. Android's write history covers only days. Neither shows use before the device was set up.
- **Command errors.** The kernel counts commands that returned an error, which includes harmless rejected requests. The count alone is not a sign of damage.

For these reasons BananaHealth never says that storage is new, used, refurbished or recycled.

## References

The JEDEC standards (JESD220 for UFS, JESD84 for eMMC) were not read directly. The rules come from documents that reproduce or implement them:

- SK hynix UFS 4.0 datasheet, Rev 1.1: date encoding, health descriptor, WriteBooster life. The document is marked confidential, so it is cited but not included.
- [Micron UFS 2.1 datasheet](https://www.farnell.com/datasheets/3151256.pdf): date example, life estimates described as vendor specific.
- [Microsoft UFS health descriptor](https://learn.microsoft.com/en-us/windows-hardware/drivers/ddi/ufs/ns-ufs-ufs_device_health_descriptor): field layout.
- Linux `Documentation/ABI/testing/sysfs-driver-ufs`, `include/ufs/ufs_quirks.h`, `include/linux/mmc/mmc.h` and `drivers/mmc/core/`: sysfs meaning, maker IDs, eMMC register offsets.
- Android `system/core/storaged`: write history format.
