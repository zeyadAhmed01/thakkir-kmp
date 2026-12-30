package com.thakkir.shared.data

import android.content.Context
import androidx.room3.Room

fun createSebhaCounter(context: Context, name: String = "sebha.db", initial: Preferences = Preferences()): SebhaCounter {
    val app = context.applicationContext
    val builder = Room.databaseBuilder<SebhaDatabase>(
        context = app,
        name = app.getDatabasePath(name).absolutePath,
    )
    return SebhaCounter(openDatabase(builder), initial)
}
