package com.asistentevoz.app

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.asistentevoz.parser.Command
import com.asistentevoz.parser.CommandParser
import com.asistentevoz.parser.ContactMatcher
import com.asistentevoz.parser.EmailAddress
import com.asistentevoz.parser.EventKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

class AssistantViewModel(app: Application) : AndroidViewModel(app), SpeechController.Listener {

    val settings = AppSettings(app)
    private val calendarRepo = CalendarRepository(app)
    private val contactsRepo = ContactsRepository(app)
    private val notesRepo = NotesRepository(app)
    private val parser = CommandParser()
    private val speech = SpeechController(app, this)

    var screen by mutableStateOf(Screen.ASSISTANT)
        private set
    var listening by mutableStateOf(false)
        private set
    var liveText by mutableStateOf("")
        private set
    var heard by mutableStateOf("")
        private set
    var level by mutableFloatStateOf(0f)
        private set
    var draft by mutableStateOf<Draft?>(null)
        private set
    var status by mutableStateOf<Status?>(null)
        private set
    var notes by mutableStateOf<List<Note>>(emptyList())
        private set
    var calendars by mutableStateOf<List<CalendarInfo>>(emptyList())
        private set
    var selectedCalendarId by mutableStateOf(settings.calendarId)
        private set
    var missingPermissions by mutableStateOf(missing())
        private set

    init {
        viewModelScope.launch { notes = withContext(Dispatchers.IO) { notesRepo.all() } }
    }

    fun navigate(target: Screen) {
        screen = target
        if (target == Screen.SETTINGS) refreshCalendars()
    }

    /** Se llama al abrir la app, cuando ya se resolvieron los permisos. */
    fun onPermissionsChecked() {
        missingPermissions = missing()
        if (Manifest.permission.RECORD_AUDIO in missingPermissions) {
            status = Status("Sin permiso de micrófono no puedo escucharte. Tocá \"Dar permisos\".", isError = true)
        } else if (settings.listenOnStart && draft == null) {
            startListening()
        }
    }

    fun toggleListening() = if (listening) speech.stop() else startListening()

    fun startListening() {
        if (!granted(Manifest.permission.RECORD_AUDIO)) {
            status = Status("Necesito permiso de micrófono. Tocá \"Dar permisos\".", isError = true)
            return
        }
        status = null
        draft = null
        liveText = ""
        listening = true
        speech.start()
    }

    fun submitText(text: String) {
        if (text.isNotBlank()) {
            status = null
            handle(text)
        }
    }

    fun update(newDraft: Draft) {
        draft = newDraft
    }

    fun cancel() {
        draft = null
    }

    fun clearStatus() {
        status = null
    }

    fun confirm() {
        when (val d = draft ?: return) {
            is Draft.Event -> saveEvent(d)
            is Draft.Note -> saveNote(d)
            is Draft.WhatsApp -> sendWhatsApp(d)
            is Draft.Email -> sendEmail(d)
            is Draft.NotUnderstood -> saveNote(Draft.Note(d.text, settings.notesToCalendar))
        }
    }

    fun openEvent(eventId: Long) {
        Launchers.calendarEvent(getApplication(), eventId)?.let { status = Status(it, isError = true) }
    }

    fun deleteNote(note: Note) {
        viewModelScope.launch {
            notes = withContext(Dispatchers.IO) {
                notesRepo.delete(note.id)
                notesRepo.all()
            }
        }
    }

    fun shareNote(note: Note) {
        Launchers.shareText(getApplication(), note.text)
    }

    fun refreshCalendars() {
        if (!granted(Manifest.permission.READ_CALENDAR)) return
        viewModelScope.launch { calendars = withContext(Dispatchers.IO) { calendarRepo.writableCalendars() } }
    }

    fun chooseCalendar(id: Long) {
        settings.calendarId = id
        selectedCalendarId = id
    }

    // --- Voz ---

    override fun onReady() {
        listening = true
    }

    override fun onPartial(text: String) {
        liveText = text
    }

    override fun onLevel(rms: Float) {
        level = rms
    }

    override fun onFinalResult(text: String) {
        listening = false
        liveText = ""
        level = 0f
        handle(text)
    }

    override fun onError(message: String) {
        listening = false
        liveText = ""
        level = 0f
        status = Status(message, isError = true)
    }

    override fun onCleared() {
        speech.release()
    }

    // --- Interpretar ---

    private fun handle(text: String) {
        heard = text
        viewModelScope.launch {
            draft = withContext(Dispatchers.IO) {
                when (val cmd = parser.parse(text)) {
                    is Command.CreateEvent -> Draft.Event(
                        cmd.title, cmd.kind, cmd.date, cmd.time, cmd.reminderMinutes, currentCalendar(),
                    )
                    is Command.SaveNote -> Draft.Note(cmd.text, settings.notesToCalendar)
                    is Command.SendWhatsApp -> whatsAppDraft(cmd)
                    is Command.SendEmail -> emailDraft(cmd)
                    is Command.Unknown -> Draft.NotUnderstood(cmd.text)
                }
            }
        }
    }

    private fun whatsAppDraft(cmd: Command.SendWhatsApp): Draft.WhatsApp {
        val query = cmd.recipient
        if (query == null || !granted(Manifest.permission.READ_CONTACTS)) {
            return Draft.WhatsApp(query, emptyList(), null, cmd.message)
        }
        val matches = contactsRepo.findWhatsApp(query, settings.countryCode)
        val selected = matches.firstOrNull()?.takeIf { ContactMatcher.isClearWinner(matches.map { it.score }) }
        return Draft.WhatsApp(query, matches, selected, cmd.message)
    }

    private fun emailDraft(cmd: Command.SendEmail): Draft.Email {
        val query = cmd.recipient
        if (query == null || EmailAddress.looksLikeAddress(query) || !granted(Manifest.permission.READ_CONTACTS)) {
            val to = query?.takeIf { EmailAddress.looksLikeAddress(it) }.orEmpty()
            return Draft.Email(query, emptyList(), to, cmd.subject, cmd.body)
        }
        val matches = contactsRepo.findEmail(query)
        val to = if (ContactMatcher.isClearWinner(matches.map { it.score })) matches.first().value else ""
        return Draft.Email(query, matches, to, cmd.subject, cmd.body)
    }

    // --- Ejecutar ---

    private fun saveEvent(d: Draft.Event) {
        if (!granted(Manifest.permission.WRITE_CALENDAR)) {
            status = Status("Necesito permiso de calendario. Tocá \"Dar permisos\".", isError = true)
            return
        }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val calendar = d.calendar ?: currentCalendar() ?: return@runCatching null
                    val title = d.title.ifBlank { "Recordatorio" }
                    calendar to calendarRepo.insertEvent(
                        calendar.id, title, DESCRIPTION, d.date, d.time, d.reminderMinutes,
                    )
                }
            }
            result.onSuccess { saved ->
                status = if (saved == null) {
                    Status(NO_CALENDAR, isError = true)
                } else {
                    draft = null
                    val label = when (d.kind) {
                        EventKind.REMINDER -> "Recordatorio creado"
                        EventKind.TASK -> "Tarea agendada"
                        EventKind.EVENT -> "Evento agendado"
                    }
                    Status("$label: ${d.title} · ${Format.dateTime(d.date, d.time)}", isError = false, eventId = saved.second)
                }
            }.onFailure { e ->
                Log.e(TAG, "No se pudo guardar el evento", e)
                status = Status("No pude guardar en el calendario: ${e.message}", isError = true)
            }
        }
    }

    private fun saveNote(d: Draft.Note) {
        if (d.text.isBlank()) return
        val toCalendar = d.alsoCalendar && granted(Manifest.permission.WRITE_CALENDAR)
        viewModelScope.launch {
            val (allNotes, calendarResult) = withContext(Dispatchers.IO) {
                notesRepo.add(d.text.trim())
                val calendarEvent = if (!toCalendar) {
                    null
                } else {
                    runCatching {
                        val calendar = currentCalendar() ?: return@runCatching null
                        calendarRepo.insertEvent(
                            calendar.id, "📝 " + d.text.trim().take(NOTE_TITLE_MAX), d.text.trim(),
                            LocalDate.now(), null, null,
                        )
                    }
                }
                notesRepo.all() to calendarEvent
            }
            notes = allNotes
            draft = null
            val calendarFailed = toCalendar && calendarResult?.getOrNull() == null
            calendarResult?.exceptionOrNull()?.let { Log.e(TAG, "No se pudo guardar la nota en el calendario", it) }
            status = when {
                calendarFailed -> Status("Nota guardada en la app, pero no pude agregarla al calendario.", isError = true)
                toCalendar -> Status("Nota guardada en la app y en Calendar.", isError = false, eventId = calendarResult?.getOrNull())
                else -> Status("Nota guardada.", isError = false)
            }
        }
    }

    private fun sendWhatsApp(d: Draft.WhatsApp) {
        val error = Launchers.whatsApp(getApplication(), d.selected?.value, d.message)
        status = error?.let { Status(it, isError = true) }
        if (error == null) draft = null
    }

    private fun sendEmail(d: Draft.Email) {
        val error = Launchers.email(getApplication(), d.to, d.subject, d.body)
        status = error?.let { Status(it, isError = true) }
        if (error == null) draft = null
    }

    private fun currentCalendar(): CalendarInfo? =
        if (granted(Manifest.permission.READ_CALENDAR)) calendarRepo.chooseCalendar(settings.calendarId) else null

    private fun granted(permission: String) =
        ContextCompat.checkSelfPermission(getApplication(), permission) == PackageManager.PERMISSION_GRANTED

    private fun missing(): List<String> = PERMISSIONS.filterNot(::granted)

    companion object {
        val PERMISSIONS = listOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.READ_CALENDAR,
            Manifest.permission.WRITE_CALENDAR,
            Manifest.permission.READ_CONTACTS,
        )
        private const val TAG = "Asistente"
        private const val DESCRIPTION = "Creado por voz con Asistente de Voz"
        private const val NOTE_TITLE_MAX = 60
        private const val NO_CALENDAR =
            "No encontré un calendario en el teléfono. Abrí Google Calendar y verificá que tu cuenta esté sincronizada."
    }
}
