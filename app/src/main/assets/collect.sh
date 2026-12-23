# BananaHealth collector. READ-ONLY: every line below only reads.
# The app runs this same text twice at most: first as the normal app user, and
# then, only if you press "Read with root", through su.
# Output: key <TAB> status <TAB> value
#   V value   D permission denied   A absent   N rejected by chip/kernel   E error
# Deliberately never read: serial numbers, the MMC CID, SCSI identity pages and
# purge_status (reading it can reset a finished purge result).

put() { printf '%s\t%s\t%s\n' "$1" "$2" "$3"; }
rd() {
  v=$(cat "$2" 2>&1); r=$?
  if [ $r -eq 0 ]; then put "$1" V "$v"; return; fi
  case $v in
    *"Permission denied"*) put "$1" D "" ;;
    *"No such file"*) put "$1" A "" ;;
    *"Invalid argument"*|*"not supported"*) put "$1" N "" ;;
    *) put "$1" E "" ;;
  esac
}
none() { if [ "$(id -u)" = 0 ]; then put "$1" A ""; else put "$1" D ""; fi; }
# Add up small hexadecimal counters, one per file.
counters() {
  k=$1; shift; s=0; n=0
  for f in "$@"; do
    v=$(cat "$f" 2>/dev/null) || continue
    s=$((s + v)); n=$((n + 1))
  done
  if [ $n -gt 0 ]; then put "$k" V "$s"; else none "$k"; fi
}
# Column 7 of a block "stat" file is sectors written. awk, because Android's
# shell arithmetic is only 32 bits wide.
written() {
  k=$1; shift
  v=$(cat "$@" 2>/dev/null | awk 'NF >= 7 { s += $7; n++ } END { if (n) printf "%.0f", s }')
  if [ -n "$v" ]; then put "$k" V "$v"; else none "$k"; fi
}

put format V 1
put uid V "$(id -u)"
put bootdevice V "$(getprop ro.boot.bootdevice 2>/dev/null)"

# ---- UFS: upstream ufshcd sysfs
U=
for d in /sys/devices/platform/*/device_descriptor /sys/devices/platform/*/*/device_descriptor \
         /sys/devices/platform/*/*/*/device_descriptor /sys/devices/pci*/*/device_descriptor; do
  [ -d "$d" ] && { U=${d%/device_descriptor}; break; }
done
if [ -n "$U" ]; then
  put ufs.present V 1
  for f in specification_version manufacturing_date manufacturer_id ext_feature_sup wb_type wb_presv_us_en wb_shared_alloc_units; do rd ufs.device.$f $U/device_descriptor/$f; done
  for f in raw_device_capacity segment_size allocation_unit_size; do rd ufs.geometry.$f $U/geometry_descriptor/$f; done
  for f in eol_info life_time_estimation_a life_time_estimation_b; do rd ufs.health.$f $U/health_descriptor/$f; done
  for f in manufacturer_name product_name product_revision; do rd ufs.string.$f $U/string_descriptors/$f; done
  for f in wb_life_time_est wb_avail_buf wb_cur_buf exception_event_status; do rd ufs.attr.$f $U/attributes/$f; done
  written ufs.boot.sectors_written $U/host*/target*/*/block/sd*/stat
  counters ufs.boot.io_errors $U/host*/target*/*/ioerr_cnt
  counters ufs.boot.io_timeouts $U/host*/target*/*/iotmo_cnt
fi

# ---- eMMC: upstream mmc sysfs (removable SD cards report type SD and are skipped)
for m in /sys/class/mmc_host/mmc*/mmc*:*; do
  [ -d "$m" ] || continue
  t=$(cat "$m/type" 2>/dev/null) || { put mmc.type D ""; continue; }
  [ "$t" = MMC ] || continue
  put mmc.type V MMC
  for f in name manfid oemid date fwrev prv rev life_time pre_eol_info; do rd mmc.$f $m/$f; done
  for s in $m/block/mmcblk*/size; do rd mmc.sectors "$s"; done
  written mmc.boot.sectors_written $m/block/mmcblk*/stat
  h=${m%/*}; rd mmc.ext_csd /sys/kernel/debug/${h##*/}/${m##*/}/ext_csd
  break
done

if [ "$(id -u)" = 0 ]; then
  # Documented READ DESCRIPTOR queries through the kernel's UFS bsg node.
  if [ -n "$HELPER" ] && [ -x "$HELPER" ]; then
    for b in /dev/ufs-bsg0 /dev/bsg/ufs-bsg0; do [ -c "$b" ] && { "$HELPER" "$b"; break; }; done
  fi
  # Android's own short write history. Summed here, so app names never leave this line.
  timeout 10 dumpsys storaged 2>/dev/null | awk '
    /^[0-9]+,[0-9]+$/ { split($0, t, ","); if (!a) a = t[1]; b = t[2]; next }
    NF >= 9 && $NF ~ /^[0-9]+$/ && $(NF-7) ~ /^[0-9]+$/ {
      r += $(NF-7) + $(NF-5) + $(NF-3) + $(NF-1); w += $(NF-6) + $(NF-4) + $(NF-2) + $NF }
    END { if (a) printf "android.window_seconds\tV\t%.0f\nandroid.bytes_written\tV\t%.0f\nandroid.bytes_read\tV\t%.0f\n", b - a, w, r }'
fi
put end V 1
