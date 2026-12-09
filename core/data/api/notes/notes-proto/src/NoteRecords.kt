package org.example.app.api.notes.proto

import org.example.app.domain.note.NoteRecord
import kotlin.time.Duration.Companion.seconds

fun NoteRecord.toProto() = Note(id, title, body, updatedAtEpochMillis, deleted)

fun Note.toRecord() = NoteRecord(id, title, body, updated_at_epoch_millis, deleted)

/**
 * Keeps each message far below gRPC's default 4 MiB limit: a note at `NoteLimits`' longest is about 30 KB.
 * Longer lists are split across messages.
 */
const val NOTES_PER_MESSAGE = 50

/** How often the server sends a message on a quiet subscription; a client that hears nothing for longer reconnects. */
val HEARTBEAT_INTERVAL = 15.seconds
