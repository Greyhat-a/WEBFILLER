package ug.formpilot.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "secure_beneficiaries")
data class SecureRecordEntity(
    @PrimaryKey val id: String,
    val iv: ByteArray,
    val encryptedPayload: ByteArray,
    val updatedAt: Long
)
