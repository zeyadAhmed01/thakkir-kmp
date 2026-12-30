package com.thakkir.shared.data

import androidx.room3.*
import androidx.room3.migration.AutoMigrationSpec
import androidx.sqlite.driver.bundled.BundledSQLiteDriver

@Entity(tableName = "sebha_counter")
internal data class SebhaRow(
    @PrimaryKey val id: Int = 1,
    val count: Long = 0,
    val preferences: String? = null,
    val legacy: String? = null,
    val rollback: String? = null,
)

@Dao
internal interface SebhaDao {
    @Query("SELECT * FROM sebha_counter WHERE id = 1")
    suspend fun read(): SebhaRow?

    @Query("UPDATE sebha_counter SET count = :value WHERE id = 1")
    suspend fun updateCount(value: Long): Int

    @Upsert
    suspend fun save(row: SebhaRow)
}

// Version 1 is the initial local prototype schema, never a legacy app database.
@RenameTable(fromTableName = "counter", toTableName = "sebha_counter")
internal class NameSebhaTable : AutoMigrationSpec

@Database(
    entities = [SebhaRow::class],
    version = 3,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2, spec = NameSebhaTable::class), AutoMigration(from = 2, to = 3)],
)
@ConstructedBy(SebhaDatabaseConstructor::class)
internal abstract class SebhaDatabase : RoomDatabase() {
    abstract fun counter(): SebhaDao
}

@Suppress("KotlinNoActualForExpect")
internal expect object SebhaDatabaseConstructor : RoomDatabaseConstructor<SebhaDatabase> {
    override fun initialize(): SebhaDatabase
}

internal fun openDatabase(builder: RoomDatabase.Builder<SebhaDatabase>): SebhaDatabase =
    builder
        .setDriver(BundledSQLiteDriver())
        .build()
