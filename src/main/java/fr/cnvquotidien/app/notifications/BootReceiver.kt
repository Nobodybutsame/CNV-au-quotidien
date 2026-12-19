package fr.cnvquotidien.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import fr.cnvquotidien.app.CnvApplication
import fr.cnvquotidien.app.data.ExerciseCatalog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Redémarrage du téléphone, mise à jour de l'application, changement d'heure ou de fuseau :
 * on reprogramme les alarmes à partir du planning enregistré (les horaires sont en heure locale).
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action !in HANDLED) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val c = (context.applicationContext as CnvApplication).container
                if (action == Intent.ACTION_MY_PACKAGE_REPLACED) {
                    // Nouvelle version : on recharge les exercices avant de reconstruire le planning.
                    c.db.exerciseDao().upsertAll(ExerciseCatalog.all)
                }
                c.planService.ensurePlan(force = false)
                c.reminderService.rescheduleAll()
                c.sortieService.reschedule()
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        val HANDLED = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
        )
    }
}
