package fr.cnvquotidien.app.ui.exercise

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import fr.cnvquotidien.app.CnvApplication
import fr.cnvquotidien.app.data.ExerciseEntity
import fr.cnvquotidien.app.data.ExerciseSessionEntity
import fr.cnvquotidien.app.data.NotebookEntryEntity
import fr.cnvquotidien.app.data.ReflectionEntity
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class ExerciseViewModel(app: Application) : AndroidViewModel(app) {
    private val c = (app as CnvApplication).container
    private val idFlow = MutableStateFlow<String?>(null)
    private var sessionId: Long = -1L

    val exercise: StateFlow<ExerciseEntity?> = idFlow
        .flatMapLatest { id -> if (id == null) flowOf(null) else c.db.exerciseDao().observeById(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val reflections: StateFlow<List<ReflectionEntity>> = idFlow
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else c.db.reflectionDao().observeFor(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Notes du carnet liées à cet exercice : permettent de reprendre où l'on s'était arrêté. */
    val notes: StateFlow<List<NotebookEntryEntity>> = idFlow
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else c.db.notebookDao().observeByExercise(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val toRework: StateFlow<Boolean> = combine(idFlow, c.prefs.flow) { id, prefs ->
        id != null && id in prefs.retravailler
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun load(id: String, session: Long) {
        sessionId = session
        idFlow.value = id
    }

    fun toggleRework() {
        val id = idFlow.value ?: return
        c.appScope.launch {
            c.prefs.update {
                it.copy(retravailler = if (id in it.retravailler) it.retravailler - id else it.retravailler + id)
            }
        }
    }

    fun saveReflection(text: String) {
        val id = idFlow.value ?: return
        if (text.isBlank()) return
        c.appScope.launch {
            c.db.reflectionDao().insert(
                ReflectionEntity(exerciseId = id, text = text.trim(), createdAt = System.currentTimeMillis()),
            )
        }
    }

    /** free = exercice libre ou consultation : il apparaît dans l'historique mais ne compte pas. */
    fun finish(free: Boolean) {
        val id = idFlow.value ?: return
        val session = sessionId
        c.appScope.launch {
            val existing = if (session >= 0 && !free) c.db.sessionDao().getById(session) else null
            if (existing != null) {
                c.db.sessionDao().update(existing.copy(done = true, postponed = false, unfinished = false))
            } else {
                c.db.sessionDao().insert(
                    ExerciseSessionEntity(
                        exerciseId = id,
                        proposedAt = System.currentTimeMillis(),
                        done = true,
                        isFree = free,
                    ),
                )
            }
            // Les anciennes séances « à finir » de cet exercice sont remplacées par celle-ci.
            c.db.sessionDao().clearUnfinished(id)
        }
    }

    /** « Changer d'exercice » : un autre exercice est tiré au hasard, celui-ci n'est pas compté. */
    fun swap(onResult: (String, Long) -> Unit) {
        val id = idFlow.value ?: return
        val session = sessionId
        viewModelScope.launch {
            c.planService.swapProposal(id, session)?.let { (newId, newSession) -> onResult(newId, newSession) }
        }
    }

    /** Exercice libre : tire un autre exercice. */
    fun drawAnother(onResult: (String) -> Unit) {
        val id = idFlow.value ?: return
        viewModelScope.launch { c.planService.suggestNow(exclude = id)?.let(onResult) }
    }

    fun postpone() {
        val id = idFlow.value ?: return
        val session = sessionId
        c.appScope.launch { c.planService.postpone(id, session) }
    }

    /** « À finir plus tard ». onResult(false) : déjà reporté deux fois, l'utilisateur doit décider. */
    fun deferLater(onResult: (Boolean) -> Unit) {
        val id = idFlow.value ?: return
        val session = sessionId
        viewModelScope.launch { onResult(c.planService.deferResume(id, session)) }
    }

    /** Laisser l'exercice de côté : il ne sera plus reproposé en reprise. */
    fun leaveAside() {
        val id = idFlow.value ?: return
        c.appScope.launch { c.db.sessionDao().clearUnfinished(id) }
    }
}
