package fr.cnvquotidien.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import fr.cnvquotidien.app.CnvApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class NotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext
                val c = (app as CnvApplication).container
                when (intent.action) {
                    ACTION_ROLLOVER -> c.planService.ensurePlan(force = false)
                    ACTION_SORTIE -> NotificationHelper.deliverSortie(app)
                    ACTION_REMINDER -> {
                        val id = intent.getLongExtra(EXTRA_REMINDER_ID, -1L)
                        if (id >= 0) NotificationHelper.deliverReminder(app, id)
                    }
                    else -> {
                        val id = intent.getLongExtra(EXTRA_PLANNED_ID, -1L)
                        if (id >= 0) NotificationHelper.deliver(app, id)
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_FIRE = "fr.cnvquotidien.app.FIRE"
        const val ACTION_ROLLOVER = "fr.cnvquotidien.app.ROLLOVER"
        const val ACTION_REMINDER = "fr.cnvquotidien.app.REMINDER"
        const val ACTION_SORTIE = "fr.cnvquotidien.app.SORTIE"
        const val EXTRA_PLANNED_ID = "planned_id"
        const val EXTRA_REMINDER_ID = "reminder_id"
    }
}
