package fr.cnvquotidien.app.ui.notebook

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import fr.cnvquotidien.app.CnvApplication
import fr.cnvquotidien.app.data.NotebookEntryEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Enregistrement automatique : 0,7 s après la dernière frappe, et à la fermeture de l'écran.
 * Une note entièrement vide n'est jamais enregistrée.
 */
class NoteEditorViewModel(app: Application) : AndroidViewModel(app) {
    private val c = (app as CnvApplication).container
    private val mutex = Mutex()
    private var job: Job? = null
    private var started = false
    private var dirty = false

    var entry by mutableStateOf<NotebookEntryEntity?>(null)
        private set

    fun load(id: Long, type: String, exerciseId: String?) {
        if (started) return
        started = true
        dirty = false
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            entry = if (id >= 0) {
                c.db.notebookDao().getById(id)
            } else {
                NotebookEntryEntity(
                    type = type,
                    exerciseId = exerciseId,
                    createdAt = now,
                    updatedAt = now,
                    uid = UUID.randomUUID().toString(),
                )
            }
        }
    }

    fun edit(transform: (NotebookEntryEntity) -> NotebookEntryEntity) {
        val current = entry ?: return
        val updated = transform(current)
        if (updated == current) return
        entry = updated
        dirty = true
        job?.cancel()
        job = viewModelScope.launch {
            delay(700)
            save()
        }
    }

    /** À appeler à la fermeture : la sauvegarde survit à l'écran. */
    fun flush() {
        job?.cancel()
        if (!dirty) return
        c.appScope.launch { save() }
    }

    /** Bouton « Enregistrer » : sauvegarde puis prévient l'écran (true si une note a été enregistrée). */
    fun saveNow(onDone: (Boolean) -> Unit) {
        job?.cancel()
        c.appScope.launch {
            val saved = save()
            withContext(Dispatchers.Main) { onDone(saved) }
        }
    }

    private suspend fun save(): Boolean = mutex.withLock {
        val e = entry ?: return@withLock false
        if (!dirty) return@withLock e.id > 0L
        val blank = listOf(e.title, e.body, e.observation, e.feeling, e.need, e.request).all { it.isBlank() }
        if (blank) return@withLock false
        val newId = c.db.notebookDao().upsert(e.copy(title = e.title.withCapital(), updatedAt = System.currentTimeMillis()))
        if (e.id == 0L) entry = entry?.copy(id = newId)
        dirty = false
        true
    }

    fun delete(onDone: () -> Unit) {
        job?.cancel()
        val id = entry?.id ?: 0L
        entry = null
        c.appScope.launch {
            if (id > 0) {
                c.reminderService.deleteForTarget("NOTE", id.toString())
                c.db.notebookDao().delete(id)
            }
        }
        onDone()
    }
}
