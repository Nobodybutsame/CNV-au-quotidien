package fr.cnvquotidien.app.ui.notebook

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import fr.cnvquotidien.app.CnvApplication
import fr.cnvquotidien.app.data.DiscussionData
import fr.cnvquotidien.app.data.NotebookEntryEntity
import fr.cnvquotidien.app.data.Turn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID

/** Enregistrement automatique, comme pour les autres notes. Une discussion vide n'est jamais enregistrée. */
class DiscussionEditorViewModel(app: Application) : AndroidViewModel(app) {
    private val c = (app as CnvApplication).container
    private val mutex = Mutex()
    private var job: Job? = null
    private var started = false
    private var dirty = false

    var entry by mutableStateOf<NotebookEntryEntity?>(null)
        private set
    var turns by mutableStateOf<List<Turn>>(emptyList())
        private set

    fun load(id: Long) {
        if (started) return
        started = true
        dirty = false
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            if (id >= 0) {
                val e = c.db.notebookDao().getById(id)
                entry = e
                turns = DiscussionData.parse(e?.data)
            } else {
                entry = NotebookEntryEntity(
                    type = "DISCUSSION",
                    createdAt = now,
                    updatedAt = now,
                    uid = UUID.randomUUID().toString(),
                )
                turns = listOf(Turn(me = true))
            }
        }
    }

    fun editEntry(transform: (NotebookEntryEntity) -> NotebookEntryEntity) {
        val current = entry ?: return
        val updated = transform(current)
        if (updated == current) return
        entry = updated
        dirty = true
        schedule()
    }

    fun editTurn(index: Int, transform: (Turn) -> Turn) {
        if (index !in turns.indices) return
        val updated = transform(turns[index])
        if (updated == turns[index]) return
        turns = turns.toMutableList().also { it[index] = updated }
        dirty = true
        schedule()
    }

    fun addTurn(me: Boolean) {
        turns = turns + Turn(me = me)
        dirty = true
        schedule()
    }

    fun removeTurn(index: Int) {
        if (index !in turns.indices) return
        turns = turns.filterIndexed { i, _ -> i != index }
        dirty = true
        schedule()
    }

    private fun schedule() {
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
        val currentTurns = turns
        val blank = e.title.isBlank() && e.body.isBlank() && currentTurns.all { it.isBlank() }
        if (blank) return@withLock false
        val newId = c.db.notebookDao().upsert(
            e.copy(
                title = e.title.withCapital(),
                data = DiscussionData.format(currentTurns),
                updatedAt = System.currentTimeMillis(),
            ),
        )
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
