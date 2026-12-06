package ug.formpilot.data

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [SecureRecordEntity::class], version = 1, exportSchema = true)
abstract class FormPilotDatabase : RoomDatabase() {
    abstract fun beneficiaryDao(): BeneficiaryDao
}
