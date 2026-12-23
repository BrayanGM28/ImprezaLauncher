package com.bguerrero.imprezalauncher.maintenance

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

enum class MaintenanceType(val label: String) {
    OIL_CHANGE("Cambio de aceite y filtro"),
    BRAKES("Frenos"),
    TIRE_PRESSURE("Presión de llantas"),
    COOLANT("Refrigerante"),
    WIPER_FLUID("Agua limpiaparabrisas"),
    WIPER_BLADES("Plumillas"),
    AIR_FILTER("Filtro de aire"),
    TIRE_ROTATION("Rotación de llantas"),
    BRAKE_FLUID("Líquido de frenos"),
    BATTERY("Batería"),
    CUSTOM("Evento libre"),
}

@Entity(tableName = "odometer_state")
data class OdometerStateEntity(
    @PrimaryKey val id: Int = 1,
    val totalKm: Double = 0.0,
    val tripAKm: Double = 0.0,
    val tripBKm: Double = 0.0,
    val updatedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "maintenance_events")
data class MaintenanceEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val typeName: String,
    val title: String,
    val dateEpochMs: Long,
    val odometerKm: Double,
    val notes: String = "",
    val cost: Double? = null,
    val tireFlPsi: Float? = null,
    val tireFrPsi: Float? = null,
    val tireRlPsi: Float? = null,
    val tireRrPsi: Float? = null,
)

@Entity(tableName = "maintenance_reminders")
data class MaintenanceReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val typeName: String,
    val label: String,
    val intervalKm: Int? = null,
    val intervalMonths: Int? = null,
    val intervalDays: Int? = null,
    val lastDoneKm: Double = 0.0,
    val lastDoneEpochMs: Long = System.currentTimeMillis(),
    val enabled: Boolean = true,
)

@Entity(tableName = "vehicle_documents")
data class VehicleDocumentEntity(
    @PrimaryKey val docType: String, // "SOAT" | "TECNO"
    val label: String,
    val expiryEpochMs: Long? = null,
)

@Dao
interface MaintenanceDao {
    @Query("SELECT * FROM odometer_state WHERE id = 1")
    fun observeOdometer(): Flow<OdometerStateEntity?>

    @Query("SELECT * FROM odometer_state WHERE id = 1")
    suspend fun getOdometerOnce(): OdometerStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOdometer(state: OdometerStateEntity)

    @Query("SELECT * FROM maintenance_events ORDER BY dateEpochMs DESC, id DESC")
    fun observeEvents(): Flow<List<MaintenanceEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(event: MaintenanceEventEntity): Long

    @Query("DELETE FROM maintenance_events WHERE id = :id")
    suspend fun deleteEvent(id: Long)

    @Query("SELECT * FROM maintenance_reminders ORDER BY id ASC")
    fun observeReminders(): Flow<List<MaintenanceReminderEntity>>

    @Query("SELECT COUNT(*) FROM maintenance_reminders")
    suspend fun countReminders(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReminders(items: List<MaintenanceReminderEntity>)

    @Update
    suspend fun updateReminder(reminder: MaintenanceReminderEntity)

    @Query("SELECT * FROM vehicle_documents ORDER BY docType ASC")
    fun observeDocuments(): Flow<List<VehicleDocumentEntity>>

    @Query("SELECT COUNT(*) FROM vehicle_documents")
    suspend fun countDocuments(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDocument(doc: VehicleDocumentEntity)

    @Query("DELETE FROM maintenance_events")
    suspend fun clearEvents()

    @Query("DELETE FROM maintenance_reminders")
    suspend fun clearReminders()

    @Query("DELETE FROM vehicle_documents")
    suspend fun clearDocuments()
}

@Database(
    entities = [
        OdometerStateEntity::class,
        MaintenanceEventEntity::class,
        MaintenanceReminderEntity::class,
        VehicleDocumentEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class MaintenanceDatabase : RoomDatabase() {
    abstract fun dao(): MaintenanceDao

    companion object {
        fun build(context: Context): MaintenanceDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                MaintenanceDatabase::class.java,
                "impreza_maintenance.db",
            ).build()
        }
    }
}
