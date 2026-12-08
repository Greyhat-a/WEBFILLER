package ug.formpilot.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface BeneficiaryDao {
    @Query("SELECT * FROM secure_beneficiaries ORDER BY updatedAt DESC")
    suspend fun getAll(): List<SecureRecordEntity>

    @Query("SELECT * FROM secure_beneficiaries WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SecureRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(record: SecureRecordEntity)

    @Query("DELETE FROM secure_beneficiaries WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM secure_beneficiaries")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM secure_beneficiaries")
    suspend fun count(): Int
}
