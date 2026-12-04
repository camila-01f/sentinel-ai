package com.ujmd.sentinelai

import android.content.Context
import androidx.room.*
import androidx.work.*
import kotlinx.coroutines.flow.Flow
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
    @ColumnInfo(defaultValue = "''")
    val propietario: String = "",
    val estadoSync: String = "PENDIENTE",
    val creadoEn: Long = System.currentTimeMillis()
)

@Dao
interface IncidentePendienteDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertar(item: IncidentePendienteEntity)

    @Query("SELECT * FROM incidentes_pendientes WHERE estadoSync = 'PENDIENTE' AND propietario = :propietario AND propietario != '' ORDER BY creadoEn ASC")
    suspend fun obtenerPendientes(propietario: String): List<IncidentePendienteEntity>

    @Query("SELECT COUNT(*) FROM incidentes_pendientes WHERE estadoSync = 'PENDIENTE' AND propietario = :propietario AND propietario != ''")
    fun contarPendientesFlow(propietario: String): Flow<Int>

    @Query("UPDATE incidentes_pendientes SET estadoSync = 'SINCRONIZADO' WHERE uuid IN (:uuids)")
    suspend fun marcarSincronizados(uuids: List<String>)
}

@Database(entities = [IncidentePendienteEntity::class], version = 2, exportSchema = false)
abstract class SentinelLocalDatabase : RoomDatabase() {
    abstract fun pendienteDao(): IncidentePendienteDao

    companion object {
        @Volatile
        private var INSTANCE: SentinelLocalDatabase? = null

        fun getInstance(context: Context): SentinelLocalDatabase {
            return INSTANCE ?: synchronized(this) {
                Room.databaseBuilder(
                    context.applicationContext,
                    SentinelLocalDatabase::class.java,
                    "sentinel_local.db"
                ).addMigrations(
                    object : androidx.room.migration.Migration(1, 2) {
                        override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                            db.execSQL("ALTER TABLE incidentes_pendientes ADD COLUMN propietario TEXT NOT NULL DEFAULT ''")
                        }
                    }
                ).build().also { INSTANCE = it }
            }
        }
    }
}

class RoomOfflineQueueStorage(private val context: Context) : OfflineQueueStorage {
    private val dao = SentinelLocalDatabase.getInstance(context).pendienteDao()

    private fun propietario() = SessionManager(context).propietarioOffline()

    override val pendientesCount: Flow<Int>
        get() = dao.contarPendientesFlow(propietario())

    override suspend fun guardarPendiente(req: IncidenteRequest) {
        val propietarioActual = propietario()
        check(propietarioActual.isNotBlank()) { "Sesion requerida para guardar offline" }
        dao.insertar(
            IncidentePendienteEntity(
                uuid = req.uuid,
                descripcion = req.descripcion,
                origen = req.origen,
                latitud = req.latitud,
                longitud = req.longitud,
                referencia = req.referencia,
                categoriaId = req.categoriaId,
                propietario = propietarioActual
            )
        )
    }

    override suspend fun obtenerPendientes(): List<IncidenteRequest> {
        return dao.obtenerPendientes(propietario()).map {
            IncidenteRequest(
                uuid = it.uuid,
                descripcion = it.descripcion,
                origen = it.origen,
                latitud = it.latitud,
                longitud = it.longitud,
                referencia = it.referencia,
                categoriaId = it.categoriaId
            )
        }
    }

    override suspend fun marcarSincronizados(uuids: List<String>) {
        if (uuids.isNotEmpty()) dao.marcarSincronizados(uuids)
    }

    override fun programarSyncBackground() {
        SyncIncidentesWorker.programarSincronizacion(context)
    }
}

class SyncIncidentesWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val db = SentinelLocalDatabase.getInstance(applicationContext)
        val dao = db.pendienteDao()
        val sesion = SessionManager(applicationContext)
        val propietarioActual = sesion.propietarioOffline()
        if (propietarioActual.isBlank()) return Result.retry()
        val pendientes = dao.obtenerPendientes(propietarioActual).take(1)

        if (pendientes.isEmpty()) return Result.success()

        val storage = SessionManager(applicationContext)
        val api = RetrofitClient.create(storage)

        val payload = pendientes.map {
            IncidenteRequest(
                uuid = it.uuid,
                descripcion = it.descripcion,
                origen = it.origen,
                latitud = it.latitud,
                longitud = it.longitud,
                referencia = it.referencia,
                categoriaId = it.categoriaId
            )
        }

        return try {
            val response = api.sincronizarIncidentes(SyncRequest(payload))
            if (response.isSuccessful) {
                val confirmados = response.body()
                    ?.uuidsConfirmados(pendientes.map { it.uuid })
                    .orEmpty()

                if (confirmados.isNotEmpty()) {
                    dao.marcarSincronizados(confirmados)
                }

                if (dao.obtenerPendientes(propietarioActual).isNotEmpty()) {
                    return Result.retry()
                }
                Result.success()
            } else {
                Result.retry()
            }
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        fun programarSincronizacion(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val workRequest = OneTimeWorkRequestBuilder<SyncIncidentesWorker>()
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                "sync_incidentes_work",
                ExistingWorkPolicy.REPLACE,
                workRequest
            )
        }
    }
}