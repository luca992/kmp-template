package org.example.app.domain.note

import kotlinx.coroutines.flow.Flow

/** The notes on this device, and which of their changes the server has. It only stores. */
interface NoteRepository {
    /** Every note, most recently updated first. */
    val notes: Flow<List<Note>>

    fun note(id: String): Flow<Note?>

    suspend fun count(): Long

    suspend fun create(): Note

    suspend fun update(id: String, title: String, body: String)

    /** Keeps the note as a record marked deleted until the server has the deletion. */
    suspend fun delete(id: String)

    /** The notes whose latest change the server lacks, deletions included. */
    suspend fun unsynced(): List<NoteRecord>

    /**
     * Marks each of [records] synced, unless its note changed after it was read, and forgets deleted notes the server
     * has.
     */
    suspend fun markSynced(records: List<NoteRecord>)

    /** The ids of the notes the server has every change to. */
    suspend fun syncedIds(): Set<String>

    suspend fun markUnsynced(ids: Collection<String>)

    /** Stores the server's [records], except over a local change the server lacks that is newer. */
    suspend fun saveServerVersions(records: List<NoteRecord>)
}
