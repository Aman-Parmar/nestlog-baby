package com.singhsec.nestlog.ui

import com.singhsec.nestlog.core.ChildData
import com.singhsec.nestlog.core.EntryData
import com.singhsec.nestlog.core.EntryType
import com.singhsec.nestlog.data.AppSettings

/** UI callbacks. Defaults are no-ops so screenshot tests can render screens directly. */
data class Actions(
    val onSelectChild: (Long) -> Unit = {},
    val onAddChildClick: () -> Unit = {},
    val onLogType: (EntryType) -> Unit = {},
    val onQuickDiaper: (String) -> Unit = {},
    val onStopTimer: (EntryData) -> Unit = {},
    val onSwitchSide: (EntryData) -> Unit = {},
    val onEditEntry: (EntryData) -> Unit = {},
    val onOpenPaywall: () -> Unit = {},
    val onOpenPrivacy: () -> Unit = {},
    val onToggleMilestone: (String, Boolean) -> Unit = { _, _ -> },
    val onAddGrowthClick: () -> Unit = {},
    val onDeleteGrowth: (Long) -> Unit = {},
    val onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit = {},
    val onExportCsv: () -> Unit = {},
    val onExportJson: () -> Unit = {},
    val onImport: () -> Unit = {},
    val onExportPdf: () -> Unit = {},
    val onPurchase: (String) -> Unit = {},
    val onRestore: () -> Unit = {},
    val onSeedDemo: () -> Unit = {},
    val onCreateChild: (String, Long) -> Unit = { _, _ -> },
    val onRenameChild: (ChildData) -> Unit = {},
    val onDeleteChild: (ChildData) -> Unit = {},
    val onOpenUrl: (String) -> Unit = {},
    val onRequestNotifications: () -> Unit = {},
    val onSetReminder: (Boolean, Float) -> Unit = { _, _ -> },
    val onSetAppLock: (Boolean) -> Unit = {}
)

object Links {
    const val PRIVACY = "https://nestlog.singhsec.com/nestlog-privacy"
    const val SUPPORT = "https://nestlog.singhsec.com/nestlog-support"
    const val EMAIL = "support@singhsec.com"
}
