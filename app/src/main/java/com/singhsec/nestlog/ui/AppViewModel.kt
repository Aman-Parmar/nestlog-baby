package com.singhsec.nestlog.ui

import android.app.Application
import androidx.glance.appwidget.updateAll
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.singhsec.nestlog.billing.BillingManager
import com.singhsec.nestlog.billing.OfferInfo
import com.singhsec.nestlog.core.ChildData
import com.singhsec.nestlog.core.EntryData
import com.singhsec.nestlog.core.EntryType
import com.singhsec.nestlog.core.ExportFormat
import com.singhsec.nestlog.core.GrowthData
import com.singhsec.nestlog.data.AppSettings
import com.singhsec.nestlog.data.ChildEntity
import com.singhsec.nestlog.data.EntryEntity
import com.singhsec.nestlog.data.GrowthEntity
import com.singhsec.nestlog.data.MilestoneEntity
import com.singhsec.nestlog.data.NesthavenDb
import com.singhsec.nestlog.data.SettingsStore
import com.singhsec.nestlog.wear.WearStatePublisher
import com.singhsec.nestlog.widget.NesthavenWidget
import com.singhsec.nestlog.work.FeedReminderWorker
import androidx.room.withTransaction
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate

data class UiState(
    val loaded: Boolean = false,
    val settings: AppSettings = AppSettings(),
    val children: List<ChildData> = emptyList(),
    val selectedChild: ChildData? = null,
    val entries: List<EntryData> = emptyList(),
    val growth: List<GrowthData> = emptyList(),
    val milestonesDone: Map<String, Long> = emptyMap(),
    val isPro: Boolean = false,
    val offers: List<OfferInfo> = emptyList(),
    val billingMessage: String? = null,
    val toast: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val db = NesthavenDb.get(app)
    private val dao = db.dao()
    private val settingsStore = SettingsStore(app)
    val billing = BillingManager(app)

    private val timerMutex = Mutex()
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    init {
        viewModelScope.launch {
            val base = combine(settingsStore.flow, dao.childrenFlow()) { settings, children ->
                settings to children.map { it.toData() }
            }
            base.flatMapLatest { (settings, children) ->
                val selected = children.firstOrNull { it.id == settings.selectedChildId }
                    ?: children.firstOrNull()
                if (selected == null) {
                    flowOf(UiState(loaded = true, settings = settings, children = children))
                } else {
                    combine(
                        dao.entriesFlow(selected.id),
                        dao.growthFlow(selected.id),
                        dao.milestonesFlow(selected.id)
                    ) { entries, growth, milestones ->
                        UiState(
                            loaded = true,
                            settings = settings,
                            children = children,
                            selectedChild = selected,
                            entries = entries.map { it.toData() },
                            growth = growth.map { it.toData() },
                            milestonesDone = milestones.associate { it.key to it.doneAtMs }
                        )
                    }
                }
            }.collect { partial ->
                _state.value = partial.copy(
                    isPro = _state.value.isPro,
                    offers = _state.value.offers,
                    billingMessage = _state.value.billingMessage,
                    toast = _state.value.toast
                )
            }
        }
        viewModelScope.launch {
            billing.state.collect { b ->
                val wasPro = _state.value.isPro
                _state.value = _state.value.copy(
                    isPro = b.isPro,
                    offers = b.offers,
                    billingMessage = b.message
                )
                if (b.isPro != wasPro || b.isPro != _state.value.settings.proCached) {
                    updateSettings { it.copy(proCached = b.isPro) }
                    WearStatePublisher.publish(getApplication())
                }
            }
        }
        billing.start()
    }

    private fun afterChange(feedLogged: Boolean = false) {
        viewModelScope.launch {
            WearStatePublisher.publish(getApplication())
            runCatching { NesthavenWidget().updateAll(getApplication()) }
            val s = _state.value
            if (feedLogged && s.settings.reminderEnabled && s.selectedChild != null) {
                FeedReminderWorker.schedule(
                    getApplication(), s.selectedChild.id, s.settings.reminderHours
                )
            }
        }
    }

    fun toast(message: String?) {
        _state.value = _state.value.copy(toast = message)
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { settingsStore.update(transform) }
    }

    /** Reminder toggle/hours changes take effect immediately, not next feed. */
    fun setReminder(enabled: Boolean, hours: Float) {
        updateSettings { it.copy(reminderEnabled = enabled, reminderHours = hours) }
        viewModelScope.launch {
            val child = _state.value.selectedChild ?: return@launch
            if (!enabled) {
                FeedReminderWorker.cancel(getApplication(), child.id)
            } else {
                val lastFeed = dao.latestFeed(child.id)
                val intervalMs = (hours * 3600_000f).toLong()
                val delay = FeedReminderWorker.delayMs(
                    lastFeed?.startMs, System.currentTimeMillis(), intervalMs
                )
                FeedReminderWorker.schedule(getApplication(), child.id, hours, delay)
            }
        }
    }

    fun selectChild(id: Long) = updateSettings { it.copy(selectedChildId = id) }

    fun addChild(name: String, birthEpochDay: Long, onDone: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val id = dao.insertChild(
                ChildEntity(
                    name = name.trim().ifBlank { "Baby" }.take(60),
                    birthEpochDay = birthEpochDay,
                    colorIndex = _state.value.children.size % 6,
                    createdAtMs = System.currentTimeMillis()
                )
            )
            updateSettings { it.copy(selectedChildId = id, onboarded = true) }
            afterChange()
            onDone(id)
        }
    }

    fun renameChild(child: ChildData, name: String, birthEpochDay: Long) {
        viewModelScope.launch {
            dao.updateChild(ChildEntity.from(child.copy(name = name.trim().ifBlank { "Baby" }.take(60), birthEpochDay = birthEpochDay)))
            afterChange()
        }
    }

    fun deleteChild(child: ChildData) {
        viewModelScope.launch {
            db.withTransaction {
                dao.deleteEntriesForChild(child.id)
                dao.deleteGrowthForChild(child.id)
                dao.deleteMilestonesForChild(child.id)
                dao.deleteChild(child.id)
            }
            FeedReminderWorker.cancel(getApplication(), child.id)
            afterChange()
        }
    }

    fun log(entry: EntryData) {
        viewModelScope.launch {
            // Force a fresh row: a stale id must never REPLACE an existing entry.
            dao.insertEntry(EntryEntity.from(entry.copy(id = 0)))
            if (entry.type == EntryType.BOTTLE && entry.amountMl != null) {
                updateSettings { it.copy(lastBottleMl = entry.amountMl) }
            }
            afterChange(feedLogged = entry.type.isFeed)
        }
    }

    fun startTimer(type: EntryType, side: String? = null) {
        val child = _state.value.selectedChild ?: return
        // Double-taps / re-entry must not create duplicate running timers.
        // Check the DB, not just UI state: state lags the insert by a frame.
        viewModelScope.launch {
          timerMutex.withLock {
            if (dao.runningEntries(child.id).any { it.type == type.name }) {
                toast("${type.label} is already running.")
                return@withLock
            }
            dao.insertEntry(
                EntryEntity.from(
                    EntryData(
                        childId = child.id, type = type,
                        startMs = System.currentTimeMillis(), side = side, source = "phone"
                    )
                )
            )
            afterChange(feedLogged = type.isFeed)
          }
        }
    }

    fun stopTimer(entry: EntryData, amountMl: Double? = null) {
        if (entry.endMs != null) return // stale UI: already stopped
        val now = maxOf(System.currentTimeMillis(), entry.startMs)
        val stopped = accumulateBreastSegment(entry, now).copy(
            endMs = now,
            amountMl = amountMl ?: entry.amountMl
        )
        viewModelScope.launch {
            dao.updateEntry(EntryEntity.from(stopped))
            afterChange(feedLogged = entry.type.isFeed)
        }
    }

    fun switchBreastSide(entry: EntryData) {
        if (entry.type != EntryType.BREAST || entry.endMs != null) return
        val now = maxOf(System.currentTimeMillis(), entry.startMs)
        val accumulated = accumulateBreastSegment(entry, now)
        val flipped = accumulated.copy(side = if (entry.side == "R") "L" else "R")
        viewModelScope.launch {
            dao.updateEntry(EntryEntity.from(flipped))
            afterChange()
        }
    }

    private fun accumulateBreastSegment(entry: EntryData, now: Long): EntryData {
        if (entry.type != EntryType.BREAST) return entry
        val segment = ((now - entry.startMs) - entry.leftMs - entry.rightMs).coerceAtLeast(0)
        return if (entry.side == "R") {
            entry.copy(rightMs = entry.rightMs + segment)
        } else {
            entry.copy(leftMs = entry.leftMs + segment)
        }
    }

    fun updateEntry(entry: EntryData) {
        viewModelScope.launch {
            dao.updateEntry(EntryEntity.from(entry))
            afterChange()
        }
    }

    fun deleteEntry(entry: EntryData) {
        viewModelScope.launch {
            dao.deleteEntry(entry.id)
            afterChange()
        }
    }

    fun addGrowth(growth: GrowthData) {
        viewModelScope.launch {
            dao.insertGrowth(GrowthEntity.from(growth.copy(id = 0)))
            afterChange()
        }
    }

    fun deleteGrowth(growth: GrowthData) {
        viewModelScope.launch { dao.deleteGrowth(growth.id) }
    }

    fun toggleMilestone(key: String, done: Boolean) {
        val child = _state.value.selectedChild ?: return
        viewModelScope.launch {
            if (done) {
                dao.insertMilestone(
                    MilestoneEntity(child.id, key, System.currentTimeMillis())
                )
            } else {
                dao.deleteMilestone(child.id, key)
            }
        }
    }

    suspend fun exportBundle(): ExportFormat.Bundle {
        val children = dao.children().map { it.toData() }
        return ExportFormat.Bundle(
            children = children,
            entries = dao.allEntries().map { it.toData() },
            growth = dao.allGrowth().map { it.toData() },
            milestones = dao.allMilestones().map { Triple(it.childId, it.key, it.doneAtMs) }
        )
    }

    /** Import creates fresh child profiles; existing data is untouched. Returns summary. */
    fun importBundle(bundle: ExportFormat.Bundle, onDone: (String) -> Unit) {
        viewModelScope.launch {
          db.withTransaction {
            val idMap = mutableMapOf<Long, Long>()
            for (child in bundle.children) {
                if (idMap.containsKey(child.id)) continue // duplicate id in file
                val newId = dao.insertChild(
                    ChildEntity(
                        name = child.name, birthEpochDay = child.birthEpochDay,
                        colorIndex = child.colorIndex,
                        createdAtMs = System.currentTimeMillis()
                    )
                )
                idMap[child.id] = newId
            }
            var entryCount = 0
            for (entry in bundle.entries) {
                val newChildId = idMap[entry.childId] ?: continue
                dao.insertEntry(
                    EntryEntity.from(entry.copy(id = 0, childId = newChildId, source = "import"))
                )
                entryCount++
            }
            for (g in bundle.growth) {
                val newChildId = idMap[g.childId] ?: continue
                dao.insertGrowth(GrowthEntity.from(g.copy(id = 0, childId = newChildId)))
            }
            for (m in bundle.milestones) {
                val newChildId = idMap[m.first] ?: continue
                dao.insertMilestone(MilestoneEntity(newChildId, m.second, m.third))
            }
            idMap.values.firstOrNull()?.let { first ->
                updateSettings { it.copy(selectedChildId = first, onboarded = true) }
            }
            afterChange()
            onDone("Imported ${idMap.size} child profile(s) and $entryCount entries.")
          }
        }
    }

    fun importCsvEntries(rows: List<Pair<String, EntryData>>, onDone: (String) -> Unit) {
        viewModelScope.launch {
          db.withTransaction {
            val existing = dao.children().map { it.toData() }
            val byName = existing.associateBy { it.name }.toMutableMap()
            var count = 0
            for ((name, entry) in rows) {
                val child = byName[name] ?: run {
                    val id = dao.insertChild(
                        ChildEntity(
                            name = name.ifBlank { "Baby" },
                            birthEpochDay = LocalDate.now().toEpochDay(),
                            createdAtMs = System.currentTimeMillis()
                        )
                    )
                    ChildData(id, name, LocalDate.now().toEpochDay()).also { byName[name] = it }
                }
                dao.insertEntry(
                    EntryEntity.from(entry.copy(id = 0, childId = child.id, source = "import"))
                )
                count++
            }
            afterChange()
            onDone("Imported $count entries from CSV.")
          }
        }
    }

    /** Sample data so parents (and reviewers) can explore before logging for real. */
    fun seedDemoData(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            val today = LocalDate.now()
            val childId = dao.insertChild(
                ChildEntity(
                    name = "Maya (sample)",
                    birthEpochDay = today.minusDays(74).toEpochDay(),
                    colorIndex = 0,
                    createdAtMs = System.currentTimeMillis()
                )
            )
            val zone = java.time.ZoneId.systemDefault()
            fun at(daysAgo: Long, hour: Int, minute: Int): Long =
                today.minusDays(daysAgo).atTime(hour, minute).atZone(zone)
                    .toInstant().toEpochMilli()
            val demo = mutableListOf<EntryData>()
            for (d in 6L downTo 0L) {
                demo += EntryData(childId = childId, type = EntryType.SLEEP, startMs = at(d + 1, 21, 30), endMs = at(d, 5, 45), source = "sample")
                demo += EntryData(childId = childId, type = EntryType.BREAST, startMs = at(d, 6, 0), endMs = at(d, 6, 18), side = "L", leftMs = 12 * 60_000, rightMs = 6 * 60_000, source = "sample")
                demo += EntryData(childId = childId, type = EntryType.DIAPER, startMs = at(d, 6, 25), subtype = "wet", source = "sample")
                demo += EntryData(childId = childId, type = EntryType.BOTTLE, startMs = at(d, 9, 40), amountMl = 120.0, subtype = "breastmilk", source = "sample")
                demo += EntryData(childId = childId, type = EntryType.SLEEP, startMs = at(d, 8, 15), endMs = at(d, 9, 30), source = "sample")
                demo += EntryData(childId = childId, type = EntryType.DIAPER, startMs = at(d, 9, 35), subtype = "mixed", source = "sample")
                demo += EntryData(childId = childId, type = EntryType.BREAST, startMs = at(d, 12, 20), endMs = at(d, 12, 37), side = "R", leftMs = 7 * 60_000, rightMs = 10 * 60_000, source = "sample")
                demo += EntryData(childId = childId, type = EntryType.TUMMY, startMs = at(d, 10, 30), endMs = at(d, 10, 42), source = "sample")
                demo += EntryData(childId = childId, type = EntryType.SLEEP, startMs = at(d, 12, 45), endMs = at(d, 14, 0), source = "sample")
                demo += EntryData(childId = childId, type = EntryType.DIAPER, startMs = at(d, 14, 5), subtype = "wet", source = "sample")
                demo += EntryData(childId = childId, type = EntryType.BOTTLE, startMs = at(d, 15, 40), amountMl = 110.0, subtype = "formula", source = "sample")
                demo += EntryData(childId = childId, type = EntryType.SLEEP, startMs = at(d, 16, 30), endMs = at(d, 17, 15), source = "sample")
                demo += EntryData(childId = childId, type = EntryType.DIAPER, startMs = at(d, 18, 5), subtype = "wet", source = "sample")
                demo += EntryData(childId = childId, type = EntryType.PUMP, startMs = at(d, 20, 0), endMs = at(d, 20, 15), amountMl = 90.0, source = "sample")
            }
            // Don't seed future entries for today, and never seed a "completed"
            // entry ending in the future (it would inflate today's totals).
            val now = System.currentTimeMillis()
            demo.filter { it.startMs <= now && (it.endMs == null || it.endMs <= now) }
                .forEach { dao.insertEntry(EntryEntity.from(it)) }
            listOf(
                GrowthData(childId = childId, atMs = at(60, 10, 0), weightKg = 3.9, heightCm = 52.0, headCm = 36.5),
                GrowthData(childId = childId, atMs = at(30, 10, 0), weightKg = 4.8, heightCm = 56.0, headCm = 38.2),
                GrowthData(childId = childId, atMs = at(2, 10, 0), weightKg = 5.6, heightCm = 59.5, headCm = 39.8)
            ).forEach { dao.insertGrowth(GrowthEntity.from(it)) }
            dao.insertMilestone(MilestoneEntity(childId, "smile", at(10, 9, 0)))
            dao.insertMilestone(MilestoneEntity(childId, "coo", at(8, 9, 0)))
            updateSettings { it.copy(selectedChildId = childId, onboarded = true) }
            afterChange()
            onDone()
        }
    }
}
