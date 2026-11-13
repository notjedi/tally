package com.notjedi.tally.core.data.repository

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Deletes happen on one screen (detail, swipe) but the "Undo" snackbar lives in the app shell,
 * which outlives the screen. Screens post here; the shell shows the snackbar and restores on tap.
 */
@Singleton
class UndoCenter @Inject constructor() {
    data class Event(val message: String, val deleted: DeletedTransaction)

    private val _events = MutableSharedFlow<Event>(extraBufferCapacity = 4)
    val events: SharedFlow<Event> = _events

    fun deleted(message: String, deleted: DeletedTransaction) {
        _events.tryEmit(Event(message, deleted))
    }

    /** A one-tap suggestion in the same snackbar ("Always use Coffee for Starbucks?" · Yes). */
    class Prompt(val message: String, val action: String, val run: suspend () -> Unit)

    private val _prompts = MutableSharedFlow<Prompt>(extraBufferCapacity = 4)
    val prompts: SharedFlow<Prompt> = _prompts

    fun prompt(message: String, action: String, run: suspend () -> Unit) {
        _prompts.tryEmit(Prompt(message, action, run))
    }
}
