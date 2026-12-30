package com.example.data.system

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class RootKvmStatus(
    val suBinaryFound: Boolean,
    val suPath: String?,
    val rootAccessGranted: Boolean?,
    val kvmDeviceExists: Boolean,
    val kvmReadWrite: Boolean,
    val summaryAr: String
)

/**
 * Honest, passive + user-triggered Root / `/dev/kvm` detector and helper.
 * Never invokes `su` automatically on startup to avoid unwanted Magisk/KernelSU prompts.
 */
object RootKvmHelper {

    const val PHANTOM_KILLER_DISABLE_CMD =
        "device_config set_sync_disabled_for_tests persistent && device_config put activity_manager max_phantom_processes 2147483647"

    private val knownSuPaths = listOf(
        "/system/bin/su",
        "/system/xbin/su",
        "/sbin/su",
        "/su/bin/su",
        "/data/local/bin/su",
        "/data/adb/magisk/magisk",
        "/data/adb/ksu/ksud",
        "/data/adb/ap/apd"
    )

    /**
     * Passive check only (no `su` execution). Safe to call on screen open.
     */
    fun inspectPassive(): RootKvmStatus {
        val foundSu = knownSuPaths.firstOrNull { File(it).exists() }
        val kvm = File("/dev/kvm")
        val kvmExists = kvm.exists()
        val kvmRw = kvmExists && kvm.canRead() && kvm.canWrite()

        val summary = when {
            kvmRw -> "ممتاز! ملف /dev/kvm متاح للقراءة والكتابة — يمكنك تفعيل تسريع KVM لأنظمة Windows ARM64."
            foundSu != null && kvmExists -> "تم رصد ملف روت وملف /dev/kvm مقيّد الصلاحية — اضغط «فحص الروت و KVM» للتأكيد."
            foundSu != null && !kvmExists -> "تم رصد ملف روت، لكن نواة النظام الحالية لا تحتوي على /dev/kvm (تحتاج نواة تدعم KVM)."
            kvmExists -> "ملف /dev/kvm موجود لكن الجهاز بدون روت حالياً — ستبقى الخيارات محفوظة للمستقبل."
            else -> "لا يوجد روت ولا /dev/kvm حالياً. يمكنك تفعيل الخيارات الآن وستعمل تلقائياً بمجرد توفر روت ونواة داعمة."
        }

        return RootKvmStatus(
            suBinaryFound = foundSu != null,
            suPath = foundSu,
            rootAccessGranted = null,
            kvmDeviceExists = kvmExists,
            kvmReadWrite = kvmRw,
            summaryAr = summary
        )
    }

    /**
     * Active check triggered strictly by user tap. Calls `su -c id` safely with no shell injection.
     */
    suspend fun inspectWithSu(): RootKvmStatus = withContext(Dispatchers.IO) {
        val base = inspectPassive()
        val granted = runCatching {
            val proc = ProcessBuilder("su", "-c", "id")
                .redirectErrorStream(true)
                .start()
            val out = proc.inputStream.bufferedReader().readText()
            val code = proc.waitFor()
            code == 0 && out.contains("uid=0")
        }.getOrDefault(false)

        val kvm = File("/dev/kvm")
        val kvmExistsNow = if (granted) {
            runCatching {
                val p = ProcessBuilder("su", "-c", "test -c /dev/kvm && echo YES || echo NO")
                    .redirectErrorStream(true)
                    .start()
                val txt = p.inputStream.bufferedReader().readText()
                p.waitFor() == 0 && txt.contains("YES")
            }.getOrDefault(kvm.exists())
        } else kvm.exists()

        val kvmRwNow = kvm.exists() && kvm.canRead() && kvm.canWrite()

        val summary = when {
            granted && kvmExistsNow ->
                "الروت مفعّل وملف /dev/kvm موجود! يمكنك تفعيل تسريع KVM الآن لأجهزة ARM64."
            granted && !kvmExistsNow ->
                "الروت مفعّل بنجاح، لكن نواة الهاتف الحالية لا توفّر /dev/kvm (يلزم نواة مخصّصة تدعم KVM لتسريع ARM64)."
            base.suBinaryFound ->
                "وُجد ملف su لكن لم يُمنح إذن الروت للتطبيق — اسمح به من Magisk / KernelSU ثم أعد الفحص."
            else ->
                "لم يتم العثور على صلاحية الروت في هذا الجهاز حالياً — ستبقى الإعدادات جاهزة ومحفوظة للمستقبل."
        }

        base.copy(
            rootAccessGranted = granted,
            kvmDeviceExists = kvmExistsNow,
            kvmReadWrite = kvmRwNow,
            summaryAr = summary
        )
    }

    /**
     * Runs the standard Phantom Process Killer fix via Root (`su`), strictly on explicit user action.
     */
    suspend fun applyPhantomFixViaRoot(): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val ok = runCatching {
            val proc = ProcessBuilder("su", "-c", PHANTOM_KILLER_DISABLE_CMD)
                .redirectErrorStream(true)
                .start()
            proc.waitFor() == 0
        }.getOrDefault(false)

        if (ok) {
            true to "تم تعطيل حد قتل العمليات الخلفية بنجاح عبر الروت."
        } else {
            false to "تعذر التنفيذ بالروت — تأكد من توفر الروت ومنح الإذن، أو استخدم زر نسخ أمر Shizuku / ADB."
        }
    }
}
