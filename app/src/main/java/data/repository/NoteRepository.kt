package data.repository

import data.local.entity.NoteEntity
import kotlinx.coroutines.flow.Flow

//DIP: абстракция, от которой зависят экраны
interface NoteRepository {
    fun getAll(): Flow<List<NoteEntity>>
    suspend fun insert(note: NoteEntity): Long
    suspend fun delete(note: NoteEntity)
}