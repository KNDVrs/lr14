package data.repository

import data.local.dao.NoteDao
import data.local.entity.NoteEntity
import kotlinx.coroutines.flow.Flow

//SRP: этот класс отвечает ТОЛЬКО за доступ к данным
class NoteRepositoryImpl(
    private val noteDao: NoteDao
) : NoteRepository {

    override fun getAll(): Flow<List<NoteEntity>> =
        noteDao.getAll()

    override suspend fun insert(note: NoteEntity) =
        noteDao.insert(note)

    override suspend fun delete(note: NoteEntity) =
        noteDao.delete(note)
}
