package fr.cnvquotidien.app

import android.app.Application
import fr.cnvquotidien.app.data.AppContainer
import fr.cnvquotidien.app.notifications.NotificationHelper

class CnvApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        NotificationHelper.createChannel(this)
        // Le rechargement des exercices et le planning sont lancés à l'ouverture de l'application
        // (MainActivity) ou par une alarme, pas à chaque réveil du processus.
    }
}
