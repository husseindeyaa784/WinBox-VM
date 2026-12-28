package com.example.data.system

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.example.data.local.VirtualMachineEntity
import com.example.data.model.CpuArch
import com.example.data.model.DiskFormat
import com.example.data.model.NetworkAdapter
import com.example.data.model.PerformanceProfile
import com.example.data.model.StorageController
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
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:com.termux")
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

    /**
     * Generates a safe, visible Termux launch script using bash arrays so spaces/Arabic filenames,
     * missing packages, or storage permission prompts never fail silently.
     */
    fun buildOneShotTermuxBootScript(
        vm: VirtualMachineEntity,
        overrideHost: String = vm.vncHost,
        overridePort: Int = vm.vncPort,
        returnComponent: String = "com.aistudio.winboxvm.kxmvrt/com.example.MainActivity"
    ): String {
        val arch = CpuArch.fromKey(vm.archKey)
        val diskFormat = DiskFormat.fromKey(vm.diskFormatKey)
        val storage = StorageController.fromKey(vm.storageControllerKey)
        val network = NetworkAdapter.fromKey(vm.networkAdapterKey)
        val perf = PerformanceProfile.fromKey(vm.performanceProfileKey)
        val formatArg = diskFormat.extension.replace("img", "raw")
        val vmSlug = vmFolderSlug(vm)
        val targetHost = overrideHost.trim().ifBlank { "127.0.0.1" }
        val targetPort = overridePort.coerceIn(1, 65535)

        val pkgList = buildList {
            when (arch) {
                CpuArch.ARM64 -> {
                    add("qemu-system-aarch64-headless")
                    add("edk2-aarch64")
                }
                CpuArch.X86_64 -> {
                    add("qemu-system-x86-64-headless")
                }
                CpuArch.X86 -> {
                    add("qemu-system-i386-headless")
                }
            }
            add("qemu-utils")
        }.joinToString(" ")

        val isoFileName = vm.isoName?.takeIf { it.isNotBlank() } ?: "windows.iso"
        val safeIsoPattern = isoFileName.replace("'", "'\\''")
        val diskFileName = vm.diskPath.substringAfterLast('/')
        val safeDiskName = diskFileName.replace("'", "'\\''")
        val displayIdx = (targetPort - 5900).coerceAtLeast(0)
        val safeDiskOpts = "format=$formatArg,cache=writethrough,aio=threads"
        val safeTbSizeMb = perf.tbSizeMb.coerceAtMost(256)

        return buildString {
            appendLine("#!/data/data/com.termux/files/usr/bin/bash")
            appendLine("export DEBIAN_FRONTEND=noninteractive")
            appendLine("if ! command -v ${arch.qemuBinary} >/dev/null 2>&1; then")
            appendLine("  echo '[WinBox] Installing QEMU packages (first time only)...'")
            appendLine("  pkg update -y && pkg install -y -o Dpkg::Options::=\"--force-confold\" $pkgList")
            if (arch == CpuArch.X86_64 && vm.enableUefi) {
                appendLine("  pkg install -y -o Dpkg::Options::=\"--force-confold\" ovmf 2>/dev/null || true")
            }
            appendLine("fi")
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
            appendLine("ISO=\"$(find \"\$HOME/storage/shared\" -maxdepth 5 -iname '$safeIsoPattern' 2>/dev/null | head -n 1)\"")
            appendLine("if [ -z \"\$ISO\" ]; then")
            when (arch) {
                CpuArch.ARM64 -> {
                    appendLine("  ISO=\"$(find \"\$HOME/storage/shared/Download\" -maxdepth 3 \\( -iname '*arm64*.iso' -o -iname '*aarch64*.iso' \\) 2>/dev/null | head -n 1)\"")
                    appendLine("  [ -z \"\$ISO\" ] && ISO=\"$(find \"\$HOME/storage/shared/Download\" -maxdepth 3 -iname '*.iso' 2>/dev/null | head -n 1)\"")
                }
                CpuArch.X86_64 -> {
                    appendLine("  ISO=\"$(find \"\$HOME/storage/shared/Download\" -maxdepth 3 -iname '*.iso' ! -iname '*arm64*' ! -iname '*aarch64*' 2>/dev/null | head -n 1)\"")
                    appendLine("  if [ -z \"\$ISO\" ]; then")
                    appendLine("    ARM_ISO=\"$(find \"\$HOME/storage/shared/Download\" -maxdepth 3 \\( -iname '*arm64*.iso' -o -iname '*aarch64*.iso' \\) 2>/dev/null | head -n 1)\"")
                    appendLine("    if [ -n \"\$ARM_ISO\" ]; then")
                    appendLine("      echo \"[WinBox ERROR] Found ARM64 ISO: \$ARM_ISO\"")
                    appendLine("      echo 'This VM is x86_64. Please use an x64 Windows ISO, or switch VM arch to ARM64 in WinBox.'")
                    appendLine("      read -rp 'Press Enter to close...' _")
                    appendLine("      exit 1")
                    appendLine("    fi")
                    appendLine("  fi")
                }
                CpuArch.X86 -> {
                    appendLine("  ISO=\"$(find \"\$HOME/storage/shared/Download\" -maxdepth 3 -iname '*.iso' ! -iname '*arm64*' ! -iname '*aarch64*' 2>/dev/null | head -n 1)\"")
                }
            }
            appendLine("fi")
            if (arch == CpuArch.X86_64) {
                appendLine("case \"\$ISO\" in *arm64*|*ARM64*|*aarch64*|*AARCH64*)")
                appendLine("  echo \"[WinBox WARN] Selected ISO appears to be ARM64: \$ISO\"")
                appendLine("  echo 'If Windows fails to boot, switch this VM to ARM64 or select an x64 ISO.'")
                appendLine("  ;; esac")
            }
            appendLine("if [ ! -f '$safeDiskName' ]; then")
            appendLine("  if [ -z \"\$ISO\" ]; then")
            appendLine("    echo '[WinBox ERROR] ISO file not found: $safeIsoPattern'")
            appendLine("    echo 'Place your .iso file in the phone Download folder and retry.'")
            appendLine("    read -rp 'Press Enter to close...' _")
            appendLine("    exit 1")
            appendLine("  fi")
            appendLine("  echo '[WinBox] Creating persistent disk ($safeDiskName - ${vm.diskSizeGb}G)...'")
            appendLine("  qemu-img create -f $formatArg '$safeDiskName' ${vm.diskSizeGb}G || { read -rp 'Press Enter to close...' _; exit 1; }")
            appendLine("fi")
            appendLine()
            appendLine("ARGS=(-name \"$vmSlug\")")
            when (arch) {
                CpuArch.ARM64 -> appendLine("ARGS+=(-M virt -accel \"tcg,thread=multi,tb-size=$safeTbSizeMb\" -cpu cortex-a76)")
                CpuArch.X86_64 -> appendLine("ARGS+=(-M q35 -accel \"tcg,thread=multi,tb-size=$safeTbSizeMb\" -cpu max)")
                CpuArch.X86 -> appendLine("ARGS+=(-M pc -accel tcg,thread=multi -cpu pentium3)")
            }
            appendLine("ARGS+=(-smp ${vm.cpuCores} -m ${vm.ramMb}M -rtc base=localtime,clock=host)")
            appendLine()
            if (vm.enableUefi && arch == CpuArch.ARM64) {
                appendLine("for fw in \"\$PREFIX/share/qemu/edk2-aarch64-code.fd\" \"\$PREFIX/share/qemu/QEMU_EFI.fd\"; do")
                appendLine("  if [ -f \"\$fw\" ]; then")
                appendLine("    ARGS+=(-drive \"if=pflash,format=raw,readonly=on,file=\$fw\")")
                appendLine("    [ -f \"\$PREFIX/share/qemu/edk2-arm-vars.fd\" ] && [ ! -f './uefi_vars.fd' ] && cp \"\$PREFIX/share/qemu/edk2-arm-vars.fd\" './uefi_vars.fd'")
                appendLine("    [ -f './uefi_vars.fd' ] && ARGS+=(-drive \"if=pflash,format=raw,file=./uefi_vars.fd\")")
                appendLine("    break")
                appendLine("  fi")
                appendLine("done")
            } else if (vm.enableUefi && arch == CpuArch.X86_64) {
                appendLine("for fw in \"\$PREFIX/share/qemu/edk2-x86_64-code.fd\" \"/usr/share/OVMF/OVMF_CODE.fd\" \"\$PREFIX/share/ovmf/OVMF_CODE.fd\"; do")
                appendLine("  if [ -f \"\$fw\" ]; then")
                appendLine("    ARGS+=(-drive \"if=pflash,format=raw,readonly=on,file=\$fw\")")
                appendLine("    for vars in \"\$PREFIX/share/qemu/edk2-i386-vars.fd\" \"/usr/share/OVMF/OVMF_VARS.fd\" \"\$PREFIX/share/ovmf/OVMF_VARS.fd\"; do")
                appendLine("      if [ -f \"\$vars\" ] && [ ! -f './uefi_vars.fd' ]; then cp \"\$vars\" './uefi_vars.fd'; fi")
                appendLine("    done")
                appendLine("    [ -f './uefi_vars.fd' ] && ARGS+=(-drive \"if=pflash,format=raw,file=./uefi_vars.fd\")")
                appendLine("    break")
                appendLine("  fi")
                appendLine("done")
            }
            if (vm.enableTpm) {
                appendLine("echo '[WinBox] Skipping swtpm in Termux (prevents socket Connection refused).'")
                appendLine("echo '[WinBox] If Windows 11 Setup asks for TPM, press Shift+F10 and bypass LabConfig checks.'")
            }
            when (storage) {
                StorageController.AHCI_SATA -> {
                    appendLine("ARGS+=(-drive \"id=hd0,file=./$safeDiskName,$safeDiskOpts,if=none\" -device ahci,id=ahci0 -device ide-hd,drive=hd0,bus=ahci0.0)")
                }
                StorageController.NVME -> {
                    appendLine("ARGS+=(-drive \"id=hd0,file=./$safeDiskName,$safeDiskOpts,if=none\" -device nvme,serial=WINBOX01,drive=hd0)")
                }
                StorageController.IDE -> {
                    appendLine("ARGS+=(-drive \"file=./$safeDiskName,$safeDiskOpts,if=ide,index=0,media=disk\")")
                }
                StorageController.VIRTIO -> {
                    appendLine("ARGS+=(-drive \"file=./$safeDiskName,$safeDiskOpts,if=virtio\")")
                }
            }
            appendLine("if [ -n \"\$ISO\" ]; then")
            appendLine("  echo \"[WinBox] Using ISO: \$ISO\"")
            appendLine("  ARGS+=(-drive \"id=cd0,file=\$ISO,media=cdrom,readonly=on,if=none\" -device ide-cd,drive=cd0)")
            appendLine("fi")
            if (network != NetworkAdapter.NONE) {
                appendLine("ARGS+=(-netdev user,id=net0 -device ${network.qemuModel},netdev=net0)")
            } else {
                appendLine("ARGS+=(-nic none)")
            }
            appendLine("ARGS+=(-boot order=cd,menu=on -vga std -usb -device qemu-xhci -device usb-tablet -vnc $targetHost:$displayIdx)")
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
            appendLine("${arch.qemuBinary} \"\${ARGS[@]}\"")
            appendLine("RC=\$?")
            appendLine("kill \"\$WATCHER_PID\" 2>/dev/null || true")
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
