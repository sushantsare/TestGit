package com.sushant.gymone.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sushant.gymone.App
import com.sushant.gymone.data.Active
import com.sushant.gymone.data.AppClock
import com.sushant.gymone.data.BackupData
import com.sushant.gymone.data.BodySize
import com.sushant.gymone.data.BodyWeight
import com.sushant.gymone.data.DayOverride
import com.sushant.gymone.data.DayPlan
import com.sushant.gymone.data.DeviceState
import com.sushant.gymone.data.Favourite
import com.sushant.gymone.data.HistoryRow
import com.sushant.gymone.data.Library
import com.sushant.gymone.data.Logic
import com.sushant.gymone.data.PlanItem
import com.sushant.gymone.data.PlannedExercise
import com.sushant.gymone.data.Reminder
import com.sushant.gymone.data.Repo
import com.sushant.gymone.data.SetLog
import com.sushant.gymone.data.Settings
import com.sushant.gymone.data.Workout
import com.sushant.gymone.data.WorkoutItem
import com.sushant.gymone.data.WorkoutStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Everything the tabs show, read together so a screen never draws half of it. */
data class GymData(
    val today: Long, val settings: Settings, val plan: List<PlanItem>, val workouts: List<Workout>, val overrides: Map<Long, DayOverride>,
    val history: List<HistoryRow>, val weights: List<BodyWeight>, val sizes: List<BodySize>, val favourites: Set<String>,
) {
    val trainingDays: Set<Int> = plan.map { it.day }.toSet()
    fun day(date: Long): DayPlan = Logic.planFor(date, overrides)
    fun planned(dp: DayPlan, date: Long = today): List<PlannedExercise> = if (dp.skipped) emptyList() else Repo.planned(plan, dp, date, settings.easeUntil)
    fun sessions(id: String) = Logic.sessions(history, id)
    fun last(id: String) = sessions(id).lastOrNull()
    val finished: List<Workout> = workouts.filter { it.status != WorkoutStatus.ACTIVE }
}

/** The workout that is running: its exercises, the sets done so far and the timers. */
data class Live(val active: Active, val workout: Workout, val items: List<WorkoutItem>, val sets: List<SetLog>) {
    fun setsOf(item: WorkoutItem) = sets.filter { it.itemId == item.id }
    fun done(item: WorkoutItem) = setsOf(item).size >= item.sets
    val open: List<WorkoutItem> = items.filter { !done(it) }
    val cardioPage: Int = items.size + 1
}

@OptIn(ExperimentalCoroutinesApi::class)
class AppVm(application: Application) : AndroidViewModel(application) {
    private val app = application as App
    private val repo = app.repo
    private val dao = repo.dao

    val settings: StateFlow<Settings> = app.settings.flow.stateIn(viewModelScope, SharingStarted.Eagerly, app.settings.state.value ?: Settings())
    val device: StateFlow<DeviceState> = app.settings.device.stateIn(viewModelScope, SharingStarted.Eagerly, DeviceState())

    private val today = MutableStateFlow(AppClock.today())

    /** Called on resume, so the day changes after midnight. */
    fun refreshDay() {
        today.value = AppClock.today()
        viewModelScope.launch { repo.closeForgotten() }
    }

    private val record = combine(dao.plan(), dao.workouts(), dao.overrides(), dao.history(), dao.favourites()) { p, w, o, h, f ->
        GymData(0, Settings(), p, w, o.associateBy { it.date }, h, emptyList(), emptyList(), f.toSet())
    }
    val data: StateFlow<GymData?> = combine(today, app.settings.flow, record, dao.weights(), dao.sizes()) { t, s, r, w, z ->
        r.copy(today = t, settings = s, weights = w, sizes = z)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** null inside means "no workout running"; the outer null means "not read yet". */
    data class LiveBox(val live: Live?)

    val live: StateFlow<LiveBox?> = app.settings.active.map { it?.workoutId }.distinctUntilChanged().flatMapLatest { id ->
        if (id == null) {
            flowOf(LiveBox(null))
        } else {
            combine(app.settings.active, dao.observeWorkout(id), dao.observeItems(id), dao.observeSets(id)) { a, w, i, s ->
                LiveBox(if (a == null || w == null) null else Live(a, w, i, s))
            }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** The clock behind every running timer on screen. */
    val now: StateFlow<Long> = flow {
        while (true) {
            emit(AppClock.now())
            delay(TICK_MS)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), AppClock.now())

    private fun run(block: suspend () -> Unit) { viewModelScope.launch { block() } }

    fun set(change: (Settings) -> Settings) = run { app.settings.update(change) }

    // ---------- today
    /** Opens the workout only once it can be read, so the screen never finds "no workout" and leaves again. */
    fun start(then: () -> Unit) = run { repo.startWorkout(); live.first { it?.live?.items?.isNotEmpty() == true }; then() }
    fun ackWeek() = set { it.copy(weekAck = Logic.monday(AppClock.today())) }
    fun noGym(on: Boolean) = run { repo.setNoGym(on) }
    fun missedDo(day: Int) = run { repo.doMissedToday(day) }
    fun missedSkip(day: Int) = run { repo.skipMissed(day) }
    fun keepStuck(id: String) = set { s -> s.copy(stuckKept = s.stuckKept.filterNot { it.startsWith("$id@") } + "$id@${AppClock.today()}") }
    fun swapPlan(day: Int, from: String, to: String) = run { repo.swapInPlan(day, from, to) }

    // ---------- workout
    fun change(f: (Active) -> Active) = run { app.settings.changeActive(f) }
    fun page(p: Int) = change { a -> if (a.page == p) a else a.copy(page = p, lastTouch = AppClock.now()) }
    fun logSet(item: WorkoutItem, setNo: Int, weight: Double, reps: Int) = run { repo.logSet(item, setNo, weight, reps) }
    fun undoSet(item: WorkoutItem) = run { repo.undoLastSet(item.id, item.workoutId) }
    fun skipRest() = change { it.copy(restEnds = 0) }
    fun addRest(sec: Int) = change { a ->
        val now = AppClock.now()
        if (a.restEnds <= now) a else a.copy(restEnds = maxOf(now + 1, a.restEnds + sec * Repo.MS), restTotal = maxOf(1, a.restTotal + sec))
    }
    fun warmPause(on: Boolean) = change { a ->
        val now = AppClock.now()
        if (on) a.copy(warmDoneMs = a.warmMs(now), warmSince = 0) else a.copy(warmSince = now)
    }
    fun warmOver() = change { a -> a.copy(warmOver = true, warmSince = 0, warmDoneMs = a.warmMs(AppClock.now())) }
    fun cardioRun(on: Boolean) = change { a ->
        val now = AppClock.now()
        if (on) a.copy(cardioSince = now, lastTouch = now) else a.copy(cardioDoneMs = a.cardioMs(now), cardioSince = 0, lastTouch = now)
    }
    fun swap(item: WorkoutItem, to: String, everyWeek: Boolean) = run { repo.swap(item, to, everyWeek) }
    fun finish(status: Int, then: () -> Unit) = run { repo.finish(status); then() }
    fun discard(then: () -> Unit) = run { repo.discardActive(); then() }

    // ---------- plan and exercises
    fun toggleDay(day: Int, id: String, then: (Boolean) -> Unit = {}) = run { then(repo.toggleDay(day, id)) }
    fun reorder(items: List<PlanItem>) = run { repo.reorder(items) }
    fun savePlan(item: PlanItem) = run { dao.putPlan(listOf(item)) }
    fun removePlan(item: PlanItem) = run { dao.deletePlan(item.id) }
    fun favourite(id: String, on: Boolean) = run { if (on) dao.putFavourites(listOf(Favourite(id))) else dao.removeFavourite(id) }

    // ---------- progress
    fun addWeight(kg: Double) = run { dao.putWeights(listOf(BodyWeight(AppClock.today(), kg))); app.backup.auto() }
    fun addSize(arm: Double, chest: Double, waist: Double) = run { dao.putSizes(listOf(BodySize(AppClock.today(), arm, chest, waist))) }
    fun setsOf(workoutId: Long): Flow<List<SetLog>> = dao.observeSets(workoutId)
    fun saveSets(sets: List<SetLog>, then: () -> Unit) = run { dao.putSets(sets); app.backup.auto(); then() }
    fun deleteWorkout(id: Long, then: () -> Unit) = run { dao.deleteWorkout(id); app.backup.auto(); then() }

    // ---------- reminder, backup, setup
    fun reminder(on: Boolean, at: Int? = null) = run {
        app.settings.update { it.copy(reminderOn = on, reminderAt = at ?: it.reminderAt) }
        Reminder.schedule(app)
    }
    fun deviceSet(change: (DeviceState) -> DeviceState, backup: Boolean = false) = run { app.settings.updateDevice(change); if (backup) app.backup.run() }
    fun backupNow(then: (Boolean) -> Unit) = run { then(app.backup.run()) }
    fun connectDrive(uri: Uri, then: (Boolean) -> Unit) = run { then(app.backup.connect(uri)) }
    fun disconnectDrive() = run { app.backup.disconnect() }
    fun readBackup(uri: Uri?, then: (BackupData?) -> Unit) = run { then(app.backup.read(uri ?: Uri.parse(app.settings.device.first().driveUri))) }
    fun restore(b: BackupData, then: () -> Unit) = run { app.backup.restore(b); then() }

    /** A backup restored during the guide already has his weights, goal and start day, so those stay. */
    fun finishSetup(weight: Double, goal: Double) = run {
        val t = AppClock.today()
        val fresh = app.settings.now().firstDay == 0L
        if (fresh) dao.putWeights(listOf(BodyWeight(t, weight)))
        app.settings.update { s ->
            if (fresh) s.copy(setupDone = true, goalKg = goal, firstDay = t, easeUntil = t + EASE_DAYS, weekAck = Logic.monday(t)) else s.copy(setupDone = true)
        }
        app.backup.auto()
    }

    companion object {
        const val EASE_DAYS = 14
        private const val TICK_MS = 200L
        fun title(d: GymData, dp: DayPlan, count: Int) = Library.title(dp.planDay, count > 0)
    }
}
