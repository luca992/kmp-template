package org.example.app.domain.note

import kotlinx.coroutines.flow.Flow

interface NoteRepository {
    /** Every note, most recently updated first. */
    val notes: Flow<List<Note>>

    fun note(id: String): Flow<Note?>

    suspend fun count(): Long

    suspend fun create(): Note

    suspend fun update(id: String, title: String, body: String)

    suspend fun delete(id: String)
}
