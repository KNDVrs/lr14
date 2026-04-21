package com.example.lr6

import android.app.Application
import androidx.room.Room
import data.local.AppDatabase
import data.repository.NoteRepository
import data.repository.NoteRepositoryImpl

class NotesApp : Application() {

    val database: AppDatabase by lazy {
        Room.databaseBuilder(this, AppDatabase::class.java, "notes_db")
            .fallbackToDestructiveMigration()
            .build()
    }

    //SRP + DIP: репозиторий создаётся здесь один раз
    val noteRepository: NoteRepository by lazy {
        NoteRepositoryImpl(database.noteDao())
    }
}