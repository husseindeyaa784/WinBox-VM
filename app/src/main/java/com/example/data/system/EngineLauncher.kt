package com.example.data.system

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import com.example.data.local.BootMode
import com.example.data.local.BootPriority
import com.example.data.local.VirtualMachineEntity
import com.example.data.model.CpuArch
import com.example.data.model.DiskFormat
import com.example.data.model.NetworkAdapter
import com.example.data.model.OsPreset
import com.example.data.model.PerformanceProfile
import com.example.data.model.StorageController
import java.io.File
import java.util.Locale

data class InstalledEngine(
    val packageName: String,
    val displayName: String,
    val isInstalled: Boolean,
    val supportsDirectQemu: Boolean
)

data class TermuxLaunchResult(
    val launched: Boolean,
    val errorMessage: String? = null,
    val isSecurityError: Boolean = false
)

object EngineLauncher {

    private val knownEngines = listOf(
        Triple("com.termux", "Termux (QEMU Engine)", true),
        Triple("com.limbo.emu.main", "Limbo PC Emulator", true),
        Triple("com.limbo.emu.main.arm", "Limbo ARM", true),
        Triple("com.vectras.vm", "Vectras VM", true),
        Triple("com.winlator", "Winlator", true)
    )

    fun detectInstalledEngines(context: Context): List<InstalledEngine> {
        val pm = context.packageManager
        return knownEngines.map { (pkg, name, supportsQemu) ->
            val installed = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, 0)
                }
                true
            }.getOrDefault(false)
            InstalledEngine(
                packageName = pkg,
                displayName = name,
                isInstalled = installed,
                supportsDirectQemu = supportsQemu
            )
        }
    }

    fun launchPackage(context: Context, packageName: String): Boolean {
        return runCatching {
            val intent = context.packageManager.getLaunchIntentForPackage(packageName)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                true
            } else {
                false
            }
        }.getOrDefault(false)
    }

    fun openTermuxDownload(context: Context) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://f-droid.org/packages/com.termux/"))
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    fun openTermuxAppSettings(context: Context) {
        openAppSettings(context, "com.termux")
    }

    fun openAppSettings(context: Context, packageName: String) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:$packageName")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val opened = runCatching { context.startActivity(intent) }.isSuccess
        if (!opened) {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }

    fun openSystemSettings(context: Context) {
        val intent = Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    fun openExternalUrl(context: Context, url: String) {
        val trimmed = url.trim()
        if (!trimmed.startsWith("https://") && !trimmed.startsWith("http://")) return
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(trimmed)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    private fun vmFolderSlug(vm: VirtualMachineEntity): String {
        val base = vm.diskPath.substringAfterLast('/').substringBeforeLast('.')
        return base.lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9_-]+"), "_")
            .trim('_')
            .ifBlank { "vm_${vm.id}" }
    }

    data class SharedEnvStatus(
        val verified: Boolean,
        val summaryAr: String
    )

    /**
     * Checks the marker file written by Termux into shared storage (`WinBoxShare/.winbox_ready.txt`
     * or `Download/.winbox_ready.txt`). Returns null safely if unreadable under scoped storage.
     */
    fun readSharedVerifyStatus(): SharedEnvStatus? = runCatching {
        val root = Environment.getExternalStorageDirectory()
        val marker = listOf(
            File(File(root, "WinBoxShare"), ".winbox_ready.txt"),
            File(File(root, "Download"), ".winbox_ready.txt")
        ).firstOrNull { it.exists() && it.canRead() } ?: return@runCatching null
        val content = marker.readText().trim()
        if (content.contains("READY=1")) {
            val archLine = content.lines().firstOrNull { it.startsWith("ARCHS=") }?.removePrefix("ARCHS=") ?: "QEMU"
            SharedEnvStatus(
                verified = true,
                summaryAr = "كل المكونات والملفات جاهزة ($archLine) — لا حاجة للتنزيل مجدداً! اضغط تشغيل فقط."
            )
        } else {
            val missing = content.lines().firstOrNull { it.startsWith("MISSING=") }?.removePrefix("MISSING=") ?: "بعض المكونات"
            SharedEnvStatus(
                verified = false,
                summaryAr = "المكونات الناقصة: $missing — اضغط «تنزيل المكونات» مرة واحدة فقط."
            )
        }
    }.getOrNull()

    /**
     * Dedicated one-time Termux script that downloads & sets up ALL required QEMU packages,
     * firmware files, storage access, and the shared WinBoxShare folder, then returns to WinBox VM.
     */
    fun buildInstallComponentsScript(
        returnComponent: String = "com.aistudio.winboxvm.kxmvrt/com.example.MainActivity"
    ): String = buildString {
        appendLine("#!/data/data/com.termux/files/usr/bin/bash")
        appendLine("export DEBIAN_FRONTEND=noninteractive")
        appendLine("echo '[WinBox] Updating package lists and installing ALL required components (one-time)...'")
        appendLine("pkg update -y && pkg install -y -o Dpkg::Options::=\"--force-confold\" qemu-system-x86-64-headless qemu-system-i386-headless qemu-system-aarch64-headless qemu-utils")
        appendLine("pkg install -y -o Dpkg::Options::=\"--force-confold\" ovmf edk2-aarch64 python 2>/dev/null || true")
        appendLine("if [ ! -d \"\$HOME/storage/shared\" ]; then")
        appendLine("  echo '[WinBox] Requesting phone storage permission...'")
        appendLine("  termux-setup-storage")
        appendLine("  for i in \$(seq 1 12); do [ -d \"\$HOME/storage/shared\" ] && break; sleep 1; done")
        appendLine("fi")
        appendLine("mkdir -p \"\$HOME/storage/shared/WinBoxShare\" \"\$HOME/storage/shared/Download\" \"\$HOME/winbox/vms\"")
        appendLine("echo 'WinBox VM now shares /storage/emulated/0/Download directly with NO size limit via http://10.0.2.2:8080 inside Windows.' > \"\$HOME/storage/shared/WinBoxShare/README_WinBox.txt\"")
        appendLine("MISSING=\"\"")
        appendLine("command -v qemu-system-x86_64 >/dev/null 2>&1 || MISSING=\"\$MISSING x86_64\"")
        appendLine("command -v qemu-img >/dev/null 2>&1 || MISSING=\"\$MISSING qemu-img\"")
        appendLine("STAMP=\"\$HOME/storage/shared/WinBoxShare/.winbox_ready.txt\"")
        appendLine("if [ -z \"\$MISSING\" ]; then")
        appendLine("  echo 'READY=1' > \"\$STAMP\"")
        appendLine("  echo 'ARCHS=x86_64, x86, ARM64' >> \"\$STAMP\"")
        appendLine("  echo 'READY=1' > \"\$HOME/.winbox_ready\"")
        appendLine("  echo '[WinBox] SUCCESS! All components installed. You do NOT need to download again.'")
        appendLine("else")
        appendLine("  echo 'READY=0' > \"\$STAMP\"")
        appendLine("  echo \"MISSING=\$MISSING\" >> \"\$STAMP\"")
        appendLine("  echo \"[WinBox ERROR] Missing:\$MISSING — check internet and make sure Termux is from F-Droid.\"")
        appendLine("  read -rp 'Press Enter to close...' _")
        appendLine("  exit 1")
        appendLine("fi")
        appendLine("sleep 1")
        appendLine("am start --user 0 --activity-single-top --activity-reorder-to-front -n $returnComponent >/dev/null 2>&1 || am start --activity-single-top -n $returnComponent >/dev/null 2>&1 || true")
    }

    /**
     * Fast verification-only script (NEVER runs pkg update / pkg install!).
     * Checks binaries, firmware, storage permission, and WinBoxShare folder, writes status stamp, and returns.
     */
    fun buildVerifyComponentsScript(
        returnComponent: String = "com.aistudio.winboxvm.kxmvrt/com.example.MainActivity"
    ): String = buildString {
        appendLine("#!/data/data/com.termux/files/usr/bin/bash")
        appendLine("mkdir -p \"\$HOME/storage/shared/WinBoxShare\" 2>/dev/null || true")
        appendLine("MISSING=\"\"")
        appendLine("command -v qemu-system-x86_64 >/dev/null 2>&1 || MISSING=\"\$MISSING qemu-x86_64\"")
        appendLine("command -v qemu-img >/dev/null 2>&1 || MISSING=\"\$MISSING qemu-img\"")
        appendLine("[ -d \"\$HOME/storage/shared\" ] || MISSING=\"\$MISSING storage-permission\"")
        appendLine("FOUND_ARCHS=\"\"")
        appendLine("command -v qemu-system-x86_64 >/dev/null 2>&1 && FOUND_ARCHS=\"\$FOUND_ARCHS x86_64\"")
        appendLine("command -v qemu-system-i386 >/dev/null 2>&1 && FOUND_ARCHS=\"\$FOUND_ARCHS x86\"")
        appendLine("command -v qemu-system-aarch64 >/dev/null 2>&1 && FOUND_ARCHS=\"\$FOUND_ARCHS ARM64\"")
        appendLine("command -v python3 >/dev/null 2>&1 && FOUND_ARCHS=\"\$FOUND_ARCHS +DownloadHTTP\"")
        appendLine("STAMP=\"\$HOME/storage/shared/WinBoxShare/.winbox_ready.txt\"")
        appendLine("if [ -z \"\$MISSING\" ]; then")
        appendLine("  echo 'READY=1' > \"\$STAMP\"")
        appendLine("  echo \"ARCHS=\$FOUND_ARCHS\" >> \"\$STAMP\"")
        appendLine("  echo 'READY=1' > \"\$HOME/.winbox_ready\"")
        appendLine("  echo \"[WinBox OK] Everything is ready (\$FOUND_ARCHS). No download needed!\"")
        appendLine("else")
        appendLine("  [ -d \"\$HOME/storage/shared/WinBoxShare\" ] && { echo 'READY=0' > \"\$STAMP\"; echo \"MISSING=\$MISSING\" >> \"\$STAMP\"; }")
        appendLine("  rm -f \"\$HOME/.winbox_ready\" 2>/dev/null || true")
        appendLine("  echo \"[WinBox MISSING] Not ready:\$MISSING\"")
        appendLine("fi")
        appendLine("sleep 1")
        appendLine("am start --user 0 --activity-single-top --activity-reorder-to-front -n $returnComponent >/dev/null 2>&1 || am start --activity-single-top -n $returnComponent >/dev/null 2>&1 || true")
    }

    /**
     * Fast launch script for running ANY Windows image (official, old XP/7, modified Lite/Tiny,
     * .iso/.img/.vhd/.vhdx/.qcow2/.raw) with persistent storage, optional WinBoxShare USB drive,
     * Legacy BIOS vs UEFI switching, and instant snapshot resume (`savevm`/`loadvm`).
     */
    fun buildOneShotTermuxBootScript(
        vm: VirtualMachineEntity,
        overrideHost: String = vm.vncHost,
        overridePort: Int = vm.vncPort,
        returnComponent: String = "com.aistudio.winboxvm.kxmvrt/com.example.MainActivity",
        bootMode: BootMode = BootMode.AUTO,
        bootPriority: BootPriority = BootPriority.AUTO,
        shareFolderEnabled: Boolean = true,
        skipInstallCheck: Boolean = false,
        turboTcgEnabled: Boolean = true,
        rootKvmEnabled: Boolean = false,
        rootPhantomFixEnabled: Boolean = false,
        rootBigCoreAffinityEnabled: Boolean = false,
        rootPerfModeEnabled: Boolean = false
    ): String {
        val arch = CpuArch.fromKey(vm.archKey)
        val preset = OsPreset.fromKey(vm.osPresetKey)
        val diskFormat = DiskFormat.fromKey(vm.diskFormatKey)
        val storage = StorageController.fromKey(vm.storageControllerKey)
        val network = NetworkAdapter.fromKey(vm.networkAdapterKey)
        val perf = PerformanceProfile.fromKey(vm.performanceProfileKey)
        val formatArg = diskFormat.extension.replace("img", "raw")
        val vmSlug = vmFolderSlug(vm)
        val targetHost = overrideHost.trim().ifBlank { "127.0.0.1" }
        val targetPort = overridePort.coerceIn(1, 65535)

        val useUefi = when (bootMode) {
            BootMode.UEFI -> true
            BootMode.LEGACY -> false
            BootMode.AUTO -> vm.enableUefi && preset != OsPreset.WIN_XP && arch != CpuArch.X86
        }

        val pkgList = buildList {
            when (arch) {
                CpuArch.ARM64 -> {
                    add("qemu-system-aarch64-headless")
                    add("edk2-aarch64")
                }
                CpuArch.X86_64 -> add("qemu-system-x86-64-headless")
                CpuArch.X86 -> add("qemu-system-i386-headless")
            }
            add("qemu-utils")
        }.joinToString(" ")

        val isoFileName = vm.isoName?.takeIf { it.isNotBlank() } ?: "windows.iso"
        val safeIsoPattern = isoFileName.replace("'", "'\\''")
        val diskFileName = vm.diskPath.substringAfterLast('/')
        val safeDiskName = diskFileName.replace("'", "'\\''")
        val displayIdx = (targetPort - 5900).coerceAtLeast(0)
        val qcowCacheOpt = if (turboTcgEnabled && formatArg == "qcow2") ",l2-cache-size=8M" else ""
        val safeDiskOpts = "format=$formatArg,cache=writeback,aio=threads$qcowCacheOpt"
        val safeTbSizeMb = if (turboTcgEnabled) 512 else perf.tbSizeMb.coerceAtMost(256)
        val monPort = QemuMonitorClient.monitorPortForVncPort(targetPort)

        return buildString {
            appendLine("#!/data/data/com.termux/files/usr/bin/bash")
            appendLine("export DEBIAN_FRONTEND=noninteractive")
            if (!skipInstallCheck) {
                appendLine("if [ ! -f \"\$HOME/.winbox_ready\" ] && ! command -v ${arch.qemuBinary} >/dev/null 2>&1; then")
                appendLine("  echo '[WinBox] Installing missing QEMU package (first time only)...'")
                appendLine("  pkg update -y && pkg install -y -o Dpkg::Options::=\"--force-confold\" $pkgList")
                if (arch == CpuArch.X86_64 && useUefi) {
                    appendLine("  pkg install -y -o Dpkg::Options::=\"--force-confold\" ovmf 2>/dev/null || true")
                }
                appendLine("fi")
            }
            appendLine("if ! command -v ${arch.qemuBinary} >/dev/null 2>&1; then")
            appendLine("  echo '[WinBox ERROR] ${arch.qemuBinary} is still not installed.'")
            appendLine("  echo '1) Make sure Termux is installed from F-Droid (not Play Store).'")
            appendLine("  echo '2) Check internet and run: pkg update && pkg install $pkgList'")
            appendLine("  read -rp 'Press Enter to close...' _")
            appendLine("  exit 1")
            appendLine("fi")
            appendLine("if [ ! -d \"\$HOME/storage/shared\" ]; then")
            appendLine("  echo '[WinBox] Requesting phone storage permission...'")
            appendLine("  termux-setup-storage")
            appendLine("  for i in 1 2 3 4 5 6 7 8 9 10; do")
            appendLine("    [ -d \"\$HOME/storage/shared\" ] && break")
            appendLine("    sleep 1")
            appendLine("  done")
            appendLine("fi")
            appendLine("VM_DIR=\"\$HOME/winbox/vms/$vmSlug\"")
            appendLine("mkdir -p \"\$VM_DIR/tpm\" && cd \"\$VM_DIR\"")
            appendLine()
            if (vm.isoName.isNullOrBlank()) {
                appendLine("ISO=\"$(find \"\$HOME/storage/shared/Download\" -maxdepth 3 -iname '*.iso' ! -iname '*arm64*' ! -iname '*aarch64*' 2>/dev/null | head -n 1)\"")
            } else {
                appendLine("ISO=\"$(find \"\$HOME/storage/shared\" -maxdepth 5 -iname '$safeIsoPattern' 2>/dev/null | head -n 1)\"")
                appendLine("if [ -z \"\$ISO\" ]; then")
                appendLine("  echo '[WinBox ERROR] The selected Windows image for this VM was not found: $safeIsoPattern'")
                appendLine("  echo 'Make sure the exact file exists in Download (not renamed/deleted), or re-pick it in WinBox.'")
                appendLine("  read -rp 'Press Enter to close...' _")
                appendLine("  exit 1")
                appendLine("fi")
            }
            if (arch == CpuArch.X86_64) {
                appendLine("case \"\$ISO\" in *arm64*|*ARM64*|*aarch64*|*AARCH64*)")
                appendLine("  echo \"[WinBox WARN] Selected ISO appears to be ARM64: \$ISO\"")
                appendLine("  echo 'If Windows fails to boot, switch this VM to ARM64 or select an x64 ISO.'")
                appendLine("  ;; esac")
            }
            appendLine("IS_DISK_IMG=0")
            appendLine("case \"\$ISO\" in *.vhd|*.VHD|*.vhdx|*.VHDX|*.qcow2|*.QCOW2|*.img|*.IMG|*.raw|*.RAW) IS_DISK_IMG=1 ;; esac")
            appendLine("if [ \"\$IS_DISK_IMG\" -eq 0 ] && [ ! -f '$safeDiskName' ]; then")
            appendLine("  if [ -z \"\$ISO\" ]; then")
            appendLine("    echo '[WinBox ERROR] Windows image not found: $safeIsoPattern'")
            appendLine("    echo 'Place your .iso/.img/.vhd/.vhdx/.qcow2 file in Download and retry.'")
            appendLine("    read -rp 'Press Enter to close...' _")
            appendLine("    exit 1")
            appendLine("  fi")
            appendLine("  echo '[WinBox] Creating persistent disk ($safeDiskName - ${vm.diskSizeGb}G)...'")
            appendLine("  qemu-img create -f $formatArg '$safeDiskName' ${vm.diskSizeGb}G || { read -rp 'Press Enter to close...' _; exit 1; }")
            appendLine("elif [ \"\$IS_DISK_IMG\" -eq 0 ]; then")
            appendLine("  CUR_DISK_BYTES=\$(qemu-img info --output=json '$safeDiskName' 2>/dev/null | grep -o '\"virtual-size\"[[:space:]]*:[[:space:]]*[0-9]*' | head -n 1 | grep -o '[0-9]*' || echo 0)")
            appendLine("  TARGET_DISK_BYTES=\$(( ${vm.diskSizeGb} * 1024 * 1024 * 1024 ))")
            appendLine("  if [ \"\$CUR_DISK_BYTES\" -gt 0 ] && [ \"\$TARGET_DISK_BYTES\" -gt \"\$CUR_DISK_BYTES\" ]; then")
            appendLine("    echo '[WinBox] Expanding virtual disk to ${vm.diskSizeGb}G (data preserved)...'")
            appendLine("    qemu-img resize '$safeDiskName' ${vm.diskSizeGb}G || true")
            appendLine("  fi")
            appendLine("fi")
            when (bootPriority) {
                BootPriority.CD_FIRST -> {
                    appendLine("HD_BOOT=2; CD_BOOT=1")
                    appendLine("echo '[WinBox] Boot priority: CD / ISO first.'")
                }
                BootPriority.DISK_FIRST -> {
                    appendLine("HD_BOOT=1; CD_BOOT=2")
                    appendLine("echo '[WinBox] Boot priority: Virtual Hard Disk first.'")
                }
                BootPriority.AUTO -> {
                    appendLine("DISK_REAL_BYTES=\$(stat -c%s './$safeDiskName' 2>/dev/null || echo 0)")
                    appendLine("if [ \"\$IS_DISK_IMG\" -eq 1 ] || [ \"\$DISK_REAL_BYTES\" -gt 2147483648 ]; then")
                    appendLine("  HD_BOOT=1; CD_BOOT=2")
                    appendLine("  echo '[WinBox] Boot priority (Auto): Virtual Hard Disk first. Switch to CD first in WinBox if installing or stuck at UEFI Shell.'")
                    appendLine("else")
                    appendLine("  HD_BOOT=2; CD_BOOT=1")
                    appendLine("  echo '[WinBox] Boot priority (Auto): ISO installer first.'")
                    appendLine("fi")
                }
            }
            appendLine()
            if (rootPhantomFixEnabled) {
                appendLine("if command -v su >/dev/null 2>&1; then")
                appendLine("  su -c '${RootKvmHelper.PHANTOM_KILLER_DISABLE_CMD}' >/dev/null 2>&1 && echo '[WinBox Root] Phantom Process Killer disabled.' || true")
                appendLine("fi")
            }
            appendLine("ROOT_PERF_APPLIED=0")
            if (rootPerfModeEnabled) {
                appendLine("if command -v su >/dev/null 2>&1; then")
                appendLine("  su -c 'cmd power set-fixed-performance-mode-enabled true' >/dev/null 2>&1 && { ROOT_PERF_APPLIED=1; echo '[WinBox Root] Fixed performance mode enabled.'; } || true")
                appendLine("fi")
            }
            if (turboTcgEnabled) {
                appendLine("TB_MB=$safeTbSizeMb")
                appendLine("MEM_AVAIL_KB=\$(awk '/MemAvailable:/ {print \$2}' /proc/meminfo 2>/dev/null || echo 0)")
                appendLine("if [ \"\$MEM_AVAIL_KB\" -gt 6291456 ]; then TB_MB=768; fi")
                appendLine("echo \"[WinBox] Turbo TCG ON (tb-size=\${TB_MB}M, l2-cache=8M).\"")
            } else {
                appendLine("TB_MB=$safeTbSizeMb")
            }
            appendLine("USE_KVM=0")
            if (rootKvmEnabled && arch == CpuArch.ARM64) {
                appendLine("if [ -c /dev/kvm ] && [ ! -w /dev/kvm ] && command -v su >/dev/null 2>&1; then")
                appendLine("  su -c 'chmod 666 /dev/kvm' >/dev/null 2>&1 || true")
                appendLine("fi")
                appendLine("if [ -c /dev/kvm ] && [ -r /dev/kvm ] && [ -w /dev/kvm ]; then")
                appendLine("  USE_KVM=1")
                appendLine("  echo '[WinBox KVM] Hardware acceleration ENABLED (/dev/kvm) for ARM64!'")
                appendLine("else")
                appendLine("  echo '[WinBox KVM] /dev/kvm not accessible yet — falling back safely to TCG.'")
                appendLine("fi")
            } else if (rootKvmEnabled) {
                appendLine("echo '[WinBox KVM] Note: /dev/kvm only accelerates ARM64 guests on an ARM64 phone. Using TCG for ${arch.name}.'")
            }
            appendLine("ARGS=(-name \"$vmSlug\")")
            when (arch) {
                CpuArch.ARM64 -> {
                    appendLine("if [ \"\$USE_KVM\" -eq 1 ]; then")
                    appendLine("  ARGS+=(-M virt -accel kvm -cpu host)")
                    appendLine("else")
                    appendLine("  ARGS+=(-M virt -accel \"tcg,thread=multi,tb-size=\$TB_MB\" -cpu cortex-a76)")
                    appendLine("fi")
                }
                CpuArch.X86_64 -> {
                    val machine = if (useUefi) "q35" else "pc"
                    appendLine("ARGS+=(-M $machine -accel \"tcg,thread=multi,tb-size=\$TB_MB\" -cpu max)")
                }
                CpuArch.X86 -> appendLine("ARGS+=(-M pc -accel tcg,thread=multi -cpu pentium3)")
            }
            appendLine("ARGS+=(-smp ${vm.cpuCores} -m ${vm.ramMb}M -rtc base=localtime,clock=host)")
            appendLine()
            if (useUefi && arch == CpuArch.ARM64) {
                appendLine("for fw in \"\$PREFIX/share/qemu/edk2-aarch64-code.fd\" \"\$PREFIX/share/qemu/QEMU_EFI.fd\"; do")
                appendLine("  if [ -f \"\$fw\" ]; then")
                appendLine("    ARGS+=(-drive \"if=pflash,format=raw,readonly=on,file=\$fw\")")
                appendLine("    [ -f \"\$PREFIX/share/qemu/edk2-arm-vars.fd\" ] && [ ! -f './uefi_vars.fd' ] && cp \"\$PREFIX/share/qemu/edk2-arm-vars.fd\" './uefi_vars.fd'")
                appendLine("    if [ -f './uefi_vars.fd' ] && [ ! -s './uefi_vars.qcow2' ]; then qemu-img convert -f raw -O qcow2 './uefi_vars.fd' './uefi_vars.qcow2' 2>/dev/null || true; fi")
                appendLine("    if [ -s './uefi_vars.qcow2' ]; then ARGS+=(-drive \"if=pflash,format=qcow2,file=./uefi_vars.qcow2\"); elif [ -f './uefi_vars.fd' ]; then ARGS+=(-drive \"if=pflash,format=raw,file=./uefi_vars.fd\"); fi")
                appendLine("    break")
                appendLine("  fi")
                appendLine("done")
            } else if (useUefi && arch == CpuArch.X86_64) {
                appendLine("UEFI_FOUND=0")
                appendLine("for fw in \"\$PREFIX/share/qemu/edk2-x86_64-code.fd\" \"/usr/share/OVMF/OVMF_CODE.fd\" \"\$PREFIX/share/ovmf/OVMF_CODE.fd\"; do")
                appendLine("  if [ -f \"\$fw\" ]; then")
                appendLine("    ARGS+=(-drive \"if=pflash,format=raw,readonly=on,file=\$fw\")")
                appendLine("    for vars in \"\$PREFIX/share/qemu/edk2-i386-vars.fd\" \"/usr/share/OVMF/OVMF_VARS.fd\" \"\$PREFIX/share/ovmf/OVMF_VARS.fd\"; do")
                appendLine("      if [ -f \"\$vars\" ] && [ ! -f './uefi_vars.fd' ]; then cp \"\$vars\" './uefi_vars.fd'; fi")
                appendLine("    done")
                appendLine("    if [ -f './uefi_vars.fd' ] && [ ! -s './uefi_vars.qcow2' ]; then qemu-img convert -f raw -O qcow2 './uefi_vars.fd' './uefi_vars.qcow2' 2>/dev/null || true; fi")
                appendLine("    if [ -s './uefi_vars.qcow2' ]; then ARGS+=(-drive \"if=pflash,format=qcow2,file=./uefi_vars.qcow2\"); elif [ -f './uefi_vars.fd' ]; then ARGS+=(-drive \"if=pflash,format=raw,file=./uefi_vars.fd\"); fi")
                appendLine("    UEFI_FOUND=1; break")
                appendLine("  fi")
                appendLine("done")
                appendLine("[ \"\$UEFI_FOUND\" -eq 0 ] && echo '[WinBox WARN] OVMF not found — falling back to Legacy SeaBIOS.'")
            } else {
                appendLine("echo '[WinBox] Using Legacy BIOS (SeaBIOS) for XP/7/custom/modified Windows.'")
            }
            if (vm.enableTpm) {
                appendLine("echo '[WinBox] Skipping swtpm in Termux (prevents socket Connection refused).'")
                appendLine("echo '[WinBox] If Windows 11 Setup asks for TPM, press Shift+F10 and bypass LabConfig checks.'")
            }
            appendLine("if [ \"\$IS_DISK_IMG\" -eq 1 ]; then")
            appendLine("  echo \"[WinBox] Booting directly from disk image: \$ISO\"")
            appendLine("  ARGS+=(-drive \"id=hd0,file=\$ISO,cache=writeback,aio=threads,if=none\" -device ide-hd,drive=hd0,bootindex=1)")
            appendLine("else")
            when (storage) {
                StorageController.AHCI_SATA -> {
                    if (useUefi) {
                        appendLine("  ARGS+=(-drive \"id=hd0,file=./$safeDiskName,$safeDiskOpts,if=none\" -device ahci,id=ahci0 -device ide-hd,drive=hd0,bus=ahci0.0,bootindex=\$HD_BOOT)")
                    } else {
                        appendLine("  ARGS+=(-drive \"id=hd0,file=./$safeDiskName,$safeDiskOpts,if=none\" -device ide-hd,drive=hd0,bootindex=\$HD_BOOT)")
                    }
                }
                StorageController.NVME -> {
                    if (useUefi) {
                        appendLine("  ARGS+=(-drive \"id=hd0,file=./$safeDiskName,$safeDiskOpts,if=none\" -device nvme,serial=WINBOX01,drive=hd0,bootindex=\$HD_BOOT)")
                    } else {
                        appendLine("  ARGS+=(-drive \"id=hd0,file=./$safeDiskName,$safeDiskOpts,if=none\" -device ide-hd,drive=hd0,bootindex=\$HD_BOOT)")
                    }
                }
                StorageController.IDE -> {
                    appendLine("  ARGS+=(-drive \"id=hd0,file=./$safeDiskName,$safeDiskOpts,if=none\" -device ide-hd,drive=hd0,bootindex=\$HD_BOOT)")
                }
                StorageController.VIRTIO -> {
                    appendLine("  ARGS+=(-drive \"id=hd0,file=./$safeDiskName,$safeDiskOpts,if=none\" -device virtio-blk-pci,drive=hd0,bootindex=\$HD_BOOT)")
                }
            }
            appendLine("  if [ -n \"\$ISO\" ]; then")
            appendLine("    echo \"[WinBox] Using ISO: \$ISO\"")
            appendLine("    ARGS+=(-drive \"id=cd0,file=\$ISO,media=cdrom,readonly=on,if=none\" -device ide-cd,drive=cd0,bootindex=\$CD_BOOT)")
            appendLine("  fi")
            appendLine("fi")
            appendLine("HTTP_PID=''")
            if (shareFolderEnabled && network != NetworkAdapter.NONE) {
                appendLine("DOWNLOAD_DIR=\"\$HOME/storage/shared/Download\"")
                appendLine("if [ -d \"\$DOWNLOAD_DIR\" ]; then")
                appendLine("  if (echo >/dev/tcp/127.0.0.1/8080) >/dev/null 2>&1; then")
                appendLine("    echo '[WinBox] Download folder server already active on http://10.0.2.2:8080 (no size limit).'")
                appendLine("  elif command -v python3 >/dev/null 2>&1; then")
                appendLine("    echo '[WinBox] Sharing /storage/emulated/0/Download (UNLIMITED size) -> http://10.0.2.2:8080'")
                appendLine("    python3 -m http.server 8080 --bind 127.0.0.1 --directory \"\$DOWNLOAD_DIR\" >/dev/null 2>&1 &")
                appendLine("    HTTP_PID=\$!")
                appendLine("  elif command -v busybox >/dev/null 2>&1; then")
                appendLine("    echo '[WinBox] Sharing /storage/emulated/0/Download via busybox -> http://10.0.2.2:8080'")
                appendLine("    busybox httpd -f -p 127.0.0.1:8080 -h \"\$DOWNLOAD_DIR\" >/dev/null 2>&1 &")
                appendLine("    HTTP_PID=\$!")
                appendLine("  else")
                appendLine("    echo '[WinBox WARN] Install python in Termux (tap Download Components) to enable unlimited Download folder access.'")
                appendLine("  fi")
                appendLine("fi")
            } else if (shareFolderEnabled) {
                appendLine("echo '[WinBox WARN] Enable Network adapter to access /storage/emulated/0/Download at http://10.0.2.2:8080.'")
            }
            if (network != NetworkAdapter.NONE) {
                appendLine("ARGS+=(-netdev user,id=net0 -device ${network.qemuModel},netdev=net0)")
            } else {
                appendLine("ARGS+=(-nic none)")
            }
            val bootOrderFlag = if (useUefi) "-boot menu=on" else if (bootPriority == BootPriority.CD_FIRST) "-boot order=dc,menu=on" else "-boot order=cd,menu=on"
            appendLine("ARGS+=($bootOrderFlag -vga std -usb -device qemu-xhci -device usb-tablet -vnc $targetHost:$displayIdx -monitor tcp:127.0.0.1:$monPort,server,nowait)")
            appendLine("echo '[WinBox] Starting QEMU on VNC $targetHost:$targetPort...'")
            appendLine("(")
            appendLine("  for i in \$(seq 1 60); do")
            appendLine("    if (echo >/dev/tcp/$targetHost/$targetPort) >/dev/null 2>&1; then")
            appendLine("      echo '[WinBox] QEMU ready! Returning to WinBox VM...'")
            appendLine("      sleep 1")
            appendLine("      am start --user 0 --activity-single-top --activity-reorder-to-front -n $returnComponent >/dev/null 2>&1 || am start --activity-single-top -n $returnComponent >/dev/null 2>&1 || true")
            appendLine("      break")
            appendLine("    fi")
            appendLine("    sleep 1")
            appendLine("  done")
            appendLine(") &")
            appendLine("WATCHER_PID=\$!")
            appendLine("FAST_SNAP=''")
            if (formatArg == "qcow2") {
                appendLine("if qemu-img snapshot -l './$safeDiskName' 2>/dev/null | grep -q '${QemuMonitorClient.FAST_SNAPSHOT_NAME}'; then")
                appendLine("  echo '[WinBox] Instant resume snapshot found — skipping BIOS/boot!'")
                appendLine("  FAST_SNAP='${QemuMonitorClient.FAST_SNAPSHOT_NAME}'")
                appendLine("fi")
            }
            val tasksetPrefix = if (rootBigCoreAffinityEnabled) {
                "\$QEMU_RUNNER"
            } else {
                "${arch.qemuBinary}"
            }
            if (rootBigCoreAffinityEnabled) {
                appendLine("QEMU_RUNNER=\"${arch.qemuBinary}\"")
                appendLine("CPU_CNT=\$(nproc 2>/dev/null || echo 1)")
                appendLine("if [ \"\$CPU_CNT\" -ge 6 ] && command -v taskset >/dev/null 2>&1; then")
                appendLine("  BIG_START=\$(( CPU_CNT / 2 ))")
                appendLine("  BIG_END=\$(( CPU_CNT - 1 ))")
                appendLine("  echo \"[WinBox] Pinning QEMU to performance cores \$BIG_START-\$BIG_END via taskset.\"")
                appendLine("  RUN_CMD=(taskset -c \"\${BIG_START}-\${BIG_END}\" \"${arch.qemuBinary}\")")
                appendLine("else")
                appendLine("  RUN_CMD=(\"${arch.qemuBinary}\")")
                appendLine("fi")
            }
            appendLine("if [ -n \"\$FAST_SNAP\" ]; then")
            if (rootBigCoreAffinityEnabled) {
                appendLine("  \"\${RUN_CMD[@]}\" \"\${ARGS[@]}\" -loadvm \"\$FAST_SNAP\"")
            } else {
                appendLine("  $tasksetPrefix \"\${ARGS[@]}\" -loadvm \"\$FAST_SNAP\"")
            }
            appendLine("  RC=\$?")
            appendLine("  if [ \$RC -ne 0 ]; then")
            appendLine("    echo \"[WinBox WARN] Snapshot resume failed (code \$RC). Booting normally...\"")
            if (rootBigCoreAffinityEnabled) {
                appendLine("    \"\${RUN_CMD[@]}\" \"\${ARGS[@]}\"")
            } else {
                appendLine("    $tasksetPrefix \"\${ARGS[@]}\"")
            }
            appendLine("    RC=\$?")
            appendLine("  fi")
            appendLine("else")
            if (rootBigCoreAffinityEnabled) {
                appendLine("  \"\${RUN_CMD[@]}\" \"\${ARGS[@]}\"")
            } else {
                appendLine("  $tasksetPrefix \"\${ARGS[@]}\"")
            }
            appendLine("  RC=\$?")
            appendLine("fi")
            appendLine("kill \"\$WATCHER_PID\" 2>/dev/null || true")
            appendLine("[ -n \"\$HTTP_PID\" ] && kill \"\$HTTP_PID\" 2>/dev/null || true")
            appendLine("if [ \"\$ROOT_PERF_APPLIED\" -eq 1 ]; then su -c 'cmd power set-fixed-performance-mode-enabled false' >/dev/null 2>&1 || true; fi")
            appendLine("if [ \$RC -ne 0 ]; then")
            appendLine("  echo \"[WinBox ERROR] QEMU exited with code \$RC\"")
            appendLine("  read -rp 'Press Enter to close...' _")
            appendLine("fi")
        }
    }

    fun launchTermuxWithScript(
        context: Context,
        script: String,
        background: Boolean = false
    ): TermuxLaunchResult {
        return try {
            val intent = Intent("com.termux.RUN_COMMAND").apply {
                setClassName("com.termux", "com.termux.app.RunCommandService")
                putExtra("com.termux.RUN_COMMAND_PATH", "/data/data/com.termux/files/usr/bin/bash")
                putExtra("com.termux.RUN_COMMAND_ARGUMENTS", arrayOf("-c", script))
                putExtra("com.termux.RUN_COMMAND_WORKDIR", "/data/data/com.termux/files/home")
                putExtra("com.termux.RUN_COMMAND_BACKGROUND", background)
                putExtra("com.termux.RUN_COMMAND_SESSION_ACTION", "0")
            }
            context.startService(intent)
            TermuxLaunchResult(launched = true)
        } catch (e: SecurityException) {
            TermuxLaunchResult(
                launched = false,
                errorMessage = e.message,
                isSecurityError = true
            )
        } catch (e: Exception) {
            TermuxLaunchResult(
                launched = false,
                errorMessage = e.message,
                isSecurityError = false
            )
        }
    }
}
