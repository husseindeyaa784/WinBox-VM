package com.example.data.local

import android.content.Context

enum class BootMode(val key: String, val labelAr: String) {
    AUTO("AUTO", "تلقائي"),
    UEFI("UEFI", "UEFI (Win 10/11)"),
    LEGACY("LEGACY", "Legacy (XP/7/معدّل)");

    companion object {
        fun fromKey(key: String?): BootMode =
            entries.firstOrNull { it.key == key } ?: AUTO
    }
}

enum class BootPriority(val key: String, val labelAr: String) {
    AUTO("AUTO", "تلقائي"),
    CD_FIRST("CD_FIRST", "CD / ISO أولاً"),
    DISK_FIRST("DISK_FIRST", "القرص الصلب أولاً");

    companion object {
        fun fromKey(key: String?): BootPriority =
            entries.firstOrNull { it.key == key } ?: AUTO
    }
}

/**
 * Lightweight SharedPreferences store for one-time onboarding state,
 * verified Termux/QEMU component status, and non-destructive per-VM boot options
 * (kept outside Room to avoid breaking existing installed VM databases).
 */
class WinBoxPrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("winbox_prefs", Context.MODE_PRIVATE)

    var onboardingShown: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDING_SHOWN, false)
        set(value) = prefs.edit().putBoolean(KEY_ONBOARDING_SHOWN, value).apply()

    var componentsVerified: Boolean
        get() = prefs.getBoolean(KEY_COMPONENTS_VERIFIED, false)
        set(value) = prefs.edit().putBoolean(KEY_COMPONENTS_VERIFIED, value).apply()

    var lastVerifyMessageAr: String
        get() = prefs.getString(KEY_LAST_VERIFY_MSG, "") ?: ""
        set(value) = prefs.edit().putString(KEY_LAST_VERIFY_MSG, value).apply()

    var lastVerifyTimeMs: Long
        get() = prefs.getLong(KEY_LAST_VERIFY_TIME, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_VERIFY_TIME, value).apply()

    fun getBootMode(vmId: Long): BootMode =
        BootMode.fromKey(prefs.getString("vm_${vmId}_boot_mode", BootMode.AUTO.key))

    fun setBootMode(vmId: Long, mode: BootMode) {
        prefs.edit().putString("vm_${vmId}_boot_mode", mode.key).apply()
    }

    fun getBootPriority(vmId: Long): BootPriority =
        BootPriority.fromKey(prefs.getString("vm_${vmId}_boot_priority", BootPriority.AUTO.key))

    fun setBootPriority(vmId: Long, priority: BootPriority) {
        prefs.edit().putString("vm_${vmId}_boot_priority", priority.key).apply()
    }

    fun isShareFolderEnabled(vmId: Long): Boolean =
        prefs.getBoolean("vm_${vmId}_share_folder", true)

    fun setShareFolderEnabled(vmId: Long, enabled: Boolean) {
        prefs.edit().putBoolean("vm_${vmId}_share_folder", enabled).apply()
    }

    var turboTcgEnabled: Boolean
        get() = prefs.getBoolean(KEY_TURBO_TCG, true)
        set(value) = prefs.edit().putBoolean(KEY_TURBO_TCG, value).apply()

    var rootKvmEnabled: Boolean
        get() = prefs.getBoolean(KEY_ROOT_KVM, false)
        set(value) = prefs.edit().putBoolean(KEY_ROOT_KVM, value).apply()

    var rootPhantomFixEnabled: Boolean
        get() = prefs.getBoolean(KEY_ROOT_PHANTOM_FIX, false)
        set(value) = prefs.edit().putBoolean(KEY_ROOT_PHANTOM_FIX, value).apply()

    var rootBigCoreAffinityEnabled: Boolean
        get() = prefs.getBoolean(KEY_ROOT_BIG_CORES, false)
        set(value) = prefs.edit().putBoolean(KEY_ROOT_BIG_CORES, value).apply()

    var rootPerfModeEnabled: Boolean
        get() = prefs.getBoolean(KEY_ROOT_PERF_MODE, false)
        set(value) = prefs.edit().putBoolean(KEY_ROOT_PERF_MODE, value).apply()

    companion object {
        private const val KEY_ONBOARDING_SHOWN = "onboarding_guide_shown"
        private const val KEY_COMPONENTS_VERIFIED = "components_verified"
        private const val KEY_LAST_VERIFY_MSG = "last_verify_msg_ar"
        private const val KEY_LAST_VERIFY_TIME = "last_verify_time_ms"
        private const val KEY_TURBO_TCG = "turbo_tcg_enabled"
        private const val KEY_ROOT_KVM = "root_kvm_enabled"
        private const val KEY_ROOT_PHANTOM_FIX = "root_phantom_fix_enabled"
        private const val KEY_ROOT_BIG_CORES = "root_big_core_affinity_enabled"
        private const val KEY_ROOT_PERF_MODE = "root_perf_mode_enabled"
    }
}
