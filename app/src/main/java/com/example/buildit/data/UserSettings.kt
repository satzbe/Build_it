package com.example.buildit.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.buildit.domain.ActivityLevel
import com.example.buildit.domain.ReminderStyle
import com.example.buildit.domain.WaterGoal
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import java.time.LocalDate

private val Context.userDataStore: DataStore<Preferences> by preferencesDataStore(name = "user_settings")

const val MIN_KCAL = 2000

@Serializable
data class UserSettings(
    val startWeightKg: Float? = null,
    val goalWeightKg: Float? = null,
    val goalDate: String? = null,
    val kcalLevel: Int = 2300,
    val onboardingDone: Boolean = false,
    val reminderStyle: String = ReminderStyle.KEY_ONES.key,
    val trainAtHome: Boolean = false,
    val notificationAsked: Boolean = false,
    val firstUseDate: String? = null,
    val lastBackupDate: String? = null,
    val waterGoalGlasses: Int = 8,
    val sleepGoalHours: Float = 7.5f,
    val showCalories: Boolean = true,
    /** Null when not said. Used only to suggest a water goal. */
    val male: Boolean? = null,
    /** Null for settings saved before the suggestion existed. */
    val waterGoalManual: Boolean? = null,
    /** The last bed and wake times entered, offered again the next day. */
    val bedTime: String? = null,
    val wakeTime: String? = null,
    /** Used only for suggestions. */
    val age: Int? = null,
    val heightCm: Int? = null,
    val activity: String? = null
) {
    val reminders: ReminderStyle get() = ReminderStyle.of(reminderStyle)

    private val waterChosen: Boolean get() = waterGoalManual ?: (waterGoalGlasses != 8)

    /** The goal in glasses: the user's own, or else the suggestion for [weightKg]. */
    fun waterGoal(weightKg: Float?): Int =
        if (waterChosen) waterGoalGlasses else WaterGoal.suggestedGlasses(male, weightKg ?: startWeightKg, ActivityLevel.of(activity))

    /** Gentle nudge: 14 days since the last backup, or since first use if there is none. */
    fun backupDue(today: LocalDate): Boolean {
        val since = (lastBackupDate ?: firstUseDate)?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return false
        return !today.isBefore(since.plusDays(14))
    }
}

class UserSettingsRepository(private val context: Context) {
    private object Keys {
        val START_WEIGHT = floatPreferencesKey("start_weight_kg")
        val GOAL_WEIGHT = floatPreferencesKey("goal_weight_kg")
        val GOAL_DATE = stringPreferencesKey("goal_date")
        val KCAL_LEVEL = intPreferencesKey("kcal_level")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val REMINDERS = stringPreferencesKey("reminder_style")
        val AT_HOME = booleanPreferencesKey("train_at_home")
        val ASKED = booleanPreferencesKey("notification_asked")
        val FIRST_USE = stringPreferencesKey("first_use_date")
        val LAST_BACKUP = stringPreferencesKey("last_backup_date")
        val WATER_GOAL = intPreferencesKey("water_goal_glasses")
        val SLEEP_GOAL = floatPreferencesKey("sleep_goal_hours")
        val SHOW_CALORIES = booleanPreferencesKey("show_calories")
        val MALE = booleanPreferencesKey("male")
        val WATER_GOAL_MANUAL = booleanPreferencesKey("water_goal_manual")
        val BED_TIME = stringPreferencesKey("bed_time")
        val WAKE_TIME = stringPreferencesKey("wake_time")
        val AGE = intPreferencesKey("age")
        val HEIGHT = intPreferencesKey("height_cm")
        val ACTIVITY = stringPreferencesKey("activity")
    }

    val settings: Flow<UserSettings> = context.userDataStore.data.map(::read)

    suspend fun current(): UserSettings = settings.first()

    /** Changes only what [change] changes. A value set to null is removed. */
    suspend fun update(change: (UserSettings) -> UserSettings) {
        context.userDataStore.edit { prefs ->
            val new = change(read(prefs))
            fun <T> put(key: Preferences.Key<T>, value: T?) {
                if (value == null) prefs.remove(key) else prefs[key] = value
            }
            put(Keys.START_WEIGHT, new.startWeightKg)
            put(Keys.GOAL_WEIGHT, new.goalWeightKg)
            put(Keys.GOAL_DATE, new.goalDate)
            put(Keys.KCAL_LEVEL, new.kcalLevel.coerceAtLeast(MIN_KCAL))
            put(Keys.ONBOARDING_DONE, new.onboardingDone)
            put(Keys.REMINDERS, new.reminderStyle)
            put(Keys.AT_HOME, new.trainAtHome)
            put(Keys.ASKED, new.notificationAsked)
            put(Keys.FIRST_USE, new.firstUseDate)
            put(Keys.LAST_BACKUP, new.lastBackupDate)
            put(Keys.WATER_GOAL, new.waterGoalGlasses)
            put(Keys.SLEEP_GOAL, new.sleepGoalHours)
            put(Keys.SHOW_CALORIES, new.showCalories)
            put(Keys.MALE, new.male)
            put(Keys.WATER_GOAL_MANUAL, new.waterGoalManual)
            put(Keys.BED_TIME, new.bedTime)
            put(Keys.WAKE_TIME, new.wakeTime)
            put(Keys.AGE, new.age)
            put(Keys.HEIGHT, new.heightCm)
            put(Keys.ACTIVITY, new.activity)
        }
    }

    private fun read(prefs: Preferences) = UserSettings(
        startWeightKg = prefs[Keys.START_WEIGHT],
        goalWeightKg = prefs[Keys.GOAL_WEIGHT],
        goalDate = prefs[Keys.GOAL_DATE],
        kcalLevel = prefs[Keys.KCAL_LEVEL] ?: 2300,
        onboardingDone = prefs[Keys.ONBOARDING_DONE] ?: false,
        reminderStyle = prefs[Keys.REMINDERS] ?: ReminderStyle.KEY_ONES.key,
        trainAtHome = prefs[Keys.AT_HOME] ?: false,
        notificationAsked = prefs[Keys.ASKED] ?: false,
        firstUseDate = prefs[Keys.FIRST_USE],
        lastBackupDate = prefs[Keys.LAST_BACKUP],
        waterGoalGlasses = prefs[Keys.WATER_GOAL] ?: 8,
        sleepGoalHours = prefs[Keys.SLEEP_GOAL] ?: 7.5f,
        showCalories = prefs[Keys.SHOW_CALORIES] ?: true,
        male = prefs[Keys.MALE],
        waterGoalManual = prefs[Keys.WATER_GOAL_MANUAL],
        bedTime = prefs[Keys.BED_TIME],
        wakeTime = prefs[Keys.WAKE_TIME],
        age = prefs[Keys.AGE],
        heightCm = prefs[Keys.HEIGHT],
        activity = prefs[Keys.ACTIVITY]
    )
}
