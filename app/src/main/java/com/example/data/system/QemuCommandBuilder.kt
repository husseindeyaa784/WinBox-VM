package com.example.data.system

import com.example.data.local.VirtualMachineEntity
import com.example.data.model.CpuArch
import com.example.data.model.DiskFormat
import com.example.data.model.DisplayDriver
import com.example.data.model.NetworkAdapter
import com.example.data.model.PerformanceProfile
import com.example.data.model.StorageController

object QemuCommandBuilder {

    fun buildCommand(vm: VirtualMachineEntity): String {
        val arch = CpuArch.fromKey(vm.archKey)
        val diskFormat = DiskFormat.fromKey(vm.diskFormatKey)
        val formatArg = diskFormat.extension.replace("img", "raw")
        val display = DisplayDriver.fromKey(vm.displayDriverKey)
        val network = NetworkAdapter.fromKey(vm.networkAdapterKey)
        val storage = StorageController.fromKey(vm.storageControllerKey)
        val perf = PerformanceProfile.fromKey(vm.performanceProfileKey)

        val parts = mutableListOf<String>()
        parts += arch.qemuBinary

        // Machine & CPU acceleration tuned for official & custom 64-bit Windows
        when (arch) {
            CpuArch.ARM64 -> {
                parts += "-M virt"
                if (vm.enableKvm) {
                    parts += "-accel kvm -cpu host"
                } else {
                    parts += "-accel tcg,thread=multi,tb-size=${perf.tbSizeMb} -cpu cortex-a76"
                }
            }
            CpuArch.X86_64 -> {
                parts += "-M q35"
                if (vm.enableKvm) {
                    parts += "-accel kvm -cpu host,hv_relaxed,hv_vapic,hv_spinlocks=0x1fff,hv_time"
                } else {
                    parts += "-accel tcg,thread=multi,tb-size=${perf.tbSizeMb} -cpu max,hv_relaxed,hv_vapic,hv_spinlocks=0x1fff,hv_time"
                }
            }
            CpuArch.X86 -> {
                parts += "-M pc"
                if (vm.enableKvm) {
                    parts += "-accel kvm -cpu host"
                } else {
                    parts += "-accel tcg,thread=multi -cpu pentium3"
                }
            }
        }

        parts += "-smp cores=${vm.cpuCores},threads=1,sockets=1"
        parts += "-m ${vm.ramMb}M"
        parts += "-rtc base=localtime,clock=host"

        // Firmware (auto-matches ARM64 vs x86_64 UEFI!)
        if (vm.enableUefi && arch != CpuArch.X86) {
            val fwHint = if (arch == CpuArch.ARM64) {
                "\$PREFIX/share/qemu/edk2-aarch64-code.fd"
            } else {
                "\$PREFIX/share/qemu/edk2-x86_64-code.fd"
            }
            parts += "-drive if=pflash,format=raw,readonly=on,file=\"$fwHint\""
        }

        // Virtual Disk with Windows-native storage controller & crash-safe write-through caching
        val diskFileName = vm.diskPath.substringAfterLast('/')
        val safeDiskOpts = "format=$formatArg,cache=writethrough,aio=threads"
        when (storage) {
            StorageController.AHCI_SATA -> {
                parts += "-drive id=hd0,file=\"./$diskFileName\",$safeDiskOpts,if=none"
                parts += "-device ahci,id=ahci0 -device ide-hd,drive=hd0,bus=ahci0.0"
            }
            StorageController.NVME -> {
                parts += "-drive id=hd0,file=\"./$diskFileName\",$safeDiskOpts,if=none"
                parts += "-device nvme,serial=WINBOX01,drive=hd0"
            }
            StorageController.IDE -> {
                parts += "-drive file=\"./$diskFileName\",$safeDiskOpts,if=ide,index=0,media=disk"
            }
            StorageController.VIRTIO -> {
                parts += "-drive file=\"./$diskFileName\",$safeDiskOpts,if=virtio"
            }
        }

        // Boot ISO (disk first once installed, ISO automatically when disk is blank!)
        if (!vm.isoName.isNullOrBlank()) {
            if (arch == CpuArch.X86_64 || storage == StorageController.AHCI_SATA || storage == StorageController.NVME) {
                parts += "-drive id=cd0,file=\"./${vm.isoName}\",media=cdrom,readonly=on,if=none"
                parts += "-device ide-cd,drive=cd0"
            } else {
                parts += "-cdrom \"./${vm.isoName}\""
            }
            parts += "-boot order=cd,menu=on"
        } else {
            parts += "-boot order=c,menu=on"
        }

        // Display adapter
        when (display) {
            DisplayDriver.VIRTIO_GPU -> parts += "-device virtio-gpu-pci"
            DisplayDriver.RAMFB -> parts += "-device ramfb"
            DisplayDriver.VGA_STD -> parts += "-vga std"
            DisplayDriver.VMWARE_SVGA -> parts += "-vga vmware"
        }

        // TPM 2.0 emulator hook (for official Windows 11 64-bit)
        if (vm.enableTpm) {
            parts += "-chardev socket,id=chrtpm,path=./swtpm.sock -tpmdev emulator,id=tpm0,chardev=chrtpm -device tpm-tis,tpmdev=tpm0"
        }

        if (vm.enableAudio) {
            parts += "-audiodev none,id=snd0 -device ich9-intel-hda -device hda-duplex,audiodev=snd0"
        }

        // Windows-native networking (e1000e works out-of-the-box on official Win 10/11)
        if (network != NetworkAdapter.NONE) {
            parts += "-netdev user,id=net0 -device ${network.qemuModel},netdev=net0"
        } else {
            parts += "-nic none"
        }

        val displayIndex = (vm.vncPort - 5900).coerceAtLeast(0)
        parts += "-vnc ${vm.vncHost}:$displayIndex"
        parts += "-usb -device qemu-xhci -device usb-tablet -device usb-kbd"

        return parts.joinToString(separator = " \\\n  ")
    }

    fun buildCreateDiskCommand(vm: VirtualMachineEntity): String {
        val diskFormat = DiskFormat.fromKey(vm.diskFormatKey)
        val diskFileName = vm.diskPath.substringAfterLast('/')
        val formatArg = diskFormat.extension.replace("img", "raw")
        return "qemu-img create -f $formatArg \"./$diskFileName\" ${vm.diskSizeGb}G"
    }
}
