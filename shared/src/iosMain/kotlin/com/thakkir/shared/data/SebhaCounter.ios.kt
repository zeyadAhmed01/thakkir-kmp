package com.thakkir.shared.data

import androidx.room3.Room

// The native host supplies a file in its private application support directory.
fun createSebhaCounter(path: String): SebhaCounter =
    SebhaCounter(openDatabase(Room.databaseBuilder<SebhaDatabase>(name = path)))
