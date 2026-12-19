package fr.cnvquotidien.app.data

import android.content.Context
import androidx.room.Room
import fr.cnvquotidien.app.notifications.ScheduleManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Conteneur simple des services (pas de framework d'injection). */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    /** Portée qui survit aux écrans : sauvegardes, replanification. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val db: CnvDatabase = Room.databaseBuilder(appContext, CnvDatabase::class.java, "cnv.db")
        .addMigrations(CnvDatabase.MIGRATION_1_2, CnvDatabase.MIGRATION_2_3, CnvDatabase.MIGRATION_3_4)
        .build()
    val prefs = PrefsRepository(appContext)
    val scheduleManager = ScheduleManager(appContext)
    val planService = PlanService(db, prefs, scheduleManager)
    val reminderService = ReminderService(db, scheduleManager)
    val sortieService = SortieService(prefs, scheduleManager)
}
