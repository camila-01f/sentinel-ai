package com.ujmd.sentinelai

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
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

interface OfflineQueueStorage {
    val pendientesCount: Flow<Int>
    suspend fun guardarPendiente(req: IncidenteRequest)
    suspend fun obtenerPendientes(): List<IncidenteRequest>
    suspend fun marcarSincronizados(uuids: List<String>)
    fun programarSyncBackground()
}

@Entity(tableName = "incidentes_pendientes")
data class IncidentePendienteEntity(
    @PrimaryKey val uuid: String,
    val descripcion: String,
    val origen: String,
    val latitud: Double,
    val longitud: Double,
    val referencia: String,
    val categoriaId: Long?,
    val creadoEn: Long = System.currentTimeMillis(),
    val sincronizado: Boolean = false
)

@Dao
interface IncidentePendienteDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertar(item: IncidentePendienteEntity)

    @Query("SELECT * FROM incidentes_pendientes WHERE sincronizado = 0 ORDER BY creadoEn ASC")
    suspend fun listarPendientes(): List<IncidentePendienteEntity>

    @Query("SELECT COUNT(*) FROM incidentes_pendientes WHERE sincronizado = 0")
    fun contarPendientes(): Flow<Int>

    @Query("UPDATE incidentes_pendientes SET sincronizado = 1 WHERE uuid IN (:uuids)")
    suspend fun marcarSincronizados(uuids: List<String>)
}

@Database(
    entities = [IncidentePendienteEntity::class],
    version = 1,
    exportSchema = false
)
abstract class SentinelLocalDatabase : RoomDatabase() {
    abstract fun pendienteDao(): IncidentePendienteDao

    companion object {
        @Volatile
        private var INSTANCE: SentinelLocalDatabase? = null

        fun getInstance(context: Context): SentinelLocalDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    SentinelLocalDatabase::class.java,
                    "sentinel_offline_db"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}

class RoomOfflineQueueStorage(private val context: Context) : OfflineQueueStorage {
    private val dao = SentinelLocalDatabase.getInstance(context).pendienteDao()

    override val pendientesCount: Flow<Int> = dao.contarPendientes()

    private fun formatearFechaIso(millis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
        return sdf.format(Date(millis))
    }

    override suspend fun guardarPendiente(req: IncidenteRequest) {
        dao.insertar(
            IncidentePendienteEntity(
                uuid = req.uuid,
                descripcion = req.descripcion,
                origen = req.origen,
                latitud = req.latitud,
                longitud = req.longitud,
                referencia = req.referencia,
                categoriaId = req.categoriaId,
                creadoEn = System.currentTimeMillis(),
                sincronizado = false
            )
        )
    }

    override suspend fun obtenerPendientes(): List<IncidenteRequest> {
        return dao.listarPendientes().map {
            IncidenteRequest(
                uuid = it.uuid,
                descripcion = it.descripcion,
                origen = it.origen,
                latitud = it.latitud,
                longitud = it.longitud,
                referencia = it.referencia,
                categoriaId = it.categoriaId,
                fechaReporte = formatearFechaIso(it.creadoEn)
            )
        }
    }

    override suspend fun marcarSincronizados(uuids: List<String>) {
        if (uuids.isNotEmpty()) {
            dao.marcarSincronizados(uuids)
        }
    }

    override fun programarSyncBackground() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = OneTimeWorkRequestBuilder<SyncIncidentesWorker>()
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            "sync_incidentes_offline",
            ExistingWorkPolicy.REPLACE,
            request
        )
    }
}

class SyncIncidentesWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val session = SessionManager(applicationContext)
        if (session.getToken().isNullOrBlank()) return Result.success()

        val storage = RoomOfflineQueueStorage(applicationContext)
        val pendientes = storage.obtenerPendientes()
        if (pendientes.isEmpty()) return Result.success()

        return try {
            val api = RetrofitClient.create(session)
            val sincronizadosIds = mutableListOf<String>()

            for (item in pendientes) {
                val res = api.crearIncidente(item)
                if (res.isSuccessful || res.code() == 409) {
                    sincronizadosIds.add(item.uuid)
                }
            }

            if (sincronizadosIds.isNotEmpty()) {
                storage.marcarSincronizados(sincronizadosIds)
            }

            if (sincronizadosIds.size == pendientes.size) {
                Result.success()
            } else {
                Result.retry()
            }
        } catch (_: Exception) {
            Result.retry()
        }
    }
}