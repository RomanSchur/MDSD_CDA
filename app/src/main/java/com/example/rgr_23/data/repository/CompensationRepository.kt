package com.example.rgr_23.data.repository

import com.example.rgr_23.data.local.SettingsProvider
import com.example.rgr_23.data.local.dao.CompensationEventDao
import com.example.rgr_23.data.local.dao.CompensationNodeDao
import com.example.rgr_23.data.local.dao.CompensationReadingDao
import com.example.rgr_23.data.local.entity.CompensationEventEntity
import com.example.rgr_23.data.local.entity.CompensationNodeEntity
import com.example.rgr_23.data.local.entity.CompensationReadingEntity
import com.example.rgr_23.data.remote.ApiClientProvider
import com.example.rgr_23.data.remote.dto.ControlCommandRequest
import com.example.rgr_23.data.remote.dto.ForecastPointDto
import com.example.rgr_23.data.remote.dto.TelemetryDto
import com.example.rgr_23.domain.ReactivePowerCalculator
import kotlinx.coroutines.flow.Flow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Єдина точка доступу до даних КРП (offline-first):
 * синхронізує REST API з локальною БД Room, фіксує тривоги з дедуплікацією 15 с та експортує CSV.
 */
class CompensationRepository(
    private val nodeDao: CompensationNodeDao,
    private val readingDao: CompensationReadingDao,
    private val eventDao: CompensationEventDao,
    val settingsProvider: SettingsProvider,
    private val apiProvider: ApiClientProvider,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {
    fun observeNodes(): Flow<List<CompensationNodeEntity>> = nodeDao.observeAll()
    fun observeActiveNode(): Flow<CompensationNodeEntity?> = nodeDao.observeActive()
    fun observeLatestReading(nodeId: String): Flow<CompensationReadingEntity?> = readingDao.observeLatestForNode(nodeId)
    fun observeRecentReadings(nodeId: String, limit: Int = 30): Flow<List<CompensationReadingEntity>> =
        readingDao.observeRecentForNode(nodeId, limit)
    fun observeEvents(): Flow<List<CompensationEventEntity>> = eventDao.observeAll()

    suspend fun ensureSeedData() {
        if (nodeDao.count() > 0) return
        val defaults = listOf(
            CompensationNodeEntity(
                id = "ukrm-1",
                name = "ТП-104 Цех металообробки",
                unitType = "АУКРМ-0.4-300",
                ratedKvar = 300.0,
                totalSteps = 12,
                nominalVoltageV = 400.0,
                mode = "AUTO",
                isActive = true
            ),
            CompensationNodeEntity(
                id = "ukrm-2",
                name = "ТП-218 Насосна станція №2",
                unitType = "АУКРМ-0.4-200",
                ratedKvar = 200.0,
                totalSteps = 8,
                nominalVoltageV = 400.0,
                mode = "AUTO",
                isActive = false
            ),
            CompensationNodeEntity(
                id = "ukrm-3",
                name = "РП-6 Зварювальний корпус",
                unitType = "ФКУ-0.4-400 (7%)",
                ratedKvar = 400.0,
                totalSteps = 8,
                nominalVoltageV = 400.0,
                mode = "AUTO",
                isActive = false
            ),
            CompensationNodeEntity(
                id = "ukrm-4",
                name = "ТП-305 Компресорна дільниця",
                unitType = "СТК-0.4-150",
                ratedKvar = 150.0,
                totalSteps = 6,
                nominalVoltageV = 400.0,
                mode = "STANDBY",
                isActive = false
            )
        )
        nodeDao.upsertAll(defaults)

        // Початковий офлайн-зріз, щоб графіки та моніторинг одразу мали валідні дані
        val now = clockMs()
        val seedReadings = listOf(0.935, 0.948, 0.956, 0.961, 0.954, 0.963).mapIndexed { idx, pf ->
            CompensationReadingEntity(
                nodeId = "ukrm-1",
                timestamp = now - (6 - idx) * 10_000L,
                powerFactor = pf,
                tanPhi = kotlin.math.tan(kotlin.math.acos(pf)),
                activePowerKw = 238.0 + idx * 2.5,
                reactivePowerKvar = 204.0 + idx * 1.8,
                compensatedKvar = 150.0,
                netReactiveKvar = 54.0 + idx * 1.8,
                apparentPowerKva = 248.0,
                lineVoltageV = 398.2 + idx * 0.4,
                lineCurrentA = 359.0,
                thdVoltagePct = 3.2,
                activeSteps = 6,
                mode = "AUTO"
            )
        }
        seedReadings.forEach { readingDao.insert(it) }
    }

    suspend fun selectActiveNode(nodeId: String) {
        nodeDao.setActiveNode(nodeId)
    }

    suspend fun addNode(
        name: String,
        unitType: String,
        ratedKvar: Double,
        totalSteps: Int,
        nominalVoltageV: Double
    ): Result<CompensationNodeEntity> {
        if (name.isBlank()) return Result.failure(IllegalArgumentException("Вкажіть назву об'єкта"))
        if (ratedKvar <= 0.0) return Result.failure(IllegalArgumentException("Потужність має бути > 0 кВАр"))
        if (totalSteps !in 1..24) return Result.failure(IllegalArgumentException("Кількість ступенів: 1..24"))
        val entity = CompensationNodeEntity(
            id = "ukrm-${clockMs() % 100000}",
            name = name.trim(),
            unitType = unitType.trim().ifEmpty { "АУКРМ-0.4" },
            ratedKvar = ratedKvar,
            totalSteps = totalSteps,
            nominalVoltageV = nominalVoltageV.coerceIn(220.0, 10000.0),
            mode = "AUTO",
            isActive = false
        )
        nodeDao.upsert(entity)
        return Result.success(entity)
    }

    suspend fun deleteNodeIfInactive(nodeId: String): Boolean {
        return nodeDao.deleteInactiveById(nodeId) > 0
    }

    suspend fun syncNodesFromServer(): Result<Int> {
        return try {
            val api = apiProvider.getService(settingsProvider.settings.value.serverUrl)
            val remoteNodes = api.getNodes()
            val currentActiveId = nodeDao.getActive()?.id ?: remoteNodes.firstOrNull()?.id
            val entities = remoteNodes.map { dto ->
                CompensationNodeEntity(
                    id = dto.id,
                    name = dto.name,
                    unitType = dto.unitType,
                    ratedKvar = dto.ratedKvar,
                    totalSteps = dto.totalSteps,
                    nominalVoltageV = dto.nominalVoltageV,
                    mode = dto.mode,
                    isActive = dto.id == currentActiveId
                )
            }
            nodeDao.upsertAll(entities)
            Result.success(entities.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun pollActiveNodeTelemetry(): Result<CompensationReadingEntity> {
        val active = nodeDao.getActive() ?: return Result.failure(IllegalStateException("Немає активного вузла"))
        return try {
            val api = apiProvider.getService(settingsProvider.settings.value.serverUrl)
            val dto = api.getTelemetry(active.id)
            val entity = dto.toEntity()
            readingDao.insert(entity)
            readingDao.trimOldReadings(active.id, keepCount = 120)
            nodeDao.updateMode(active.id, dto.mode)
            evaluateAndLogViolations(active, entity)
            Result.success(entity)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendControlCommand(
        nodeId: String,
        mode: String,
        manualSteps: Int? = null
    ): Result<CompensationReadingEntity> {
        return try {
            val api = apiProvider.getService(settingsProvider.settings.value.serverUrl)
            val dto = api.sendControl(nodeId, ControlCommandRequest(mode = mode, manualSteps = manualSteps))
            val entity = dto.toEntity()
            readingDao.insert(entity)
            nodeDao.updateMode(nodeId, dto.mode)
            val node = nodeDao.getAllOnce().firstOrNull { it.id == nodeId }
            val nodeLabel = node?.name ?: nodeId
            eventDao.insert(
                CompensationEventEntity(
                    nodeId = nodeId,
                    timestamp = clockMs(),
                    severity = "INFO",
                    category = "MODE_CHANGE",
                    message = "$nodeLabel: режим змінено на ${modeToUa(dto.mode)} (${dto.activeSteps}/${dto.totalSteps} ст.)"
                )
            )
            if (node != null) {
                evaluateAndLogViolations(node, entity)
            }
            Result.success(entity)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchForecast(nodeId: String): Result<List<ForecastPointDto>> {
        return try {
            val api = apiProvider.getService(settingsProvider.settings.value.serverUrl)
            Result.success(api.getForecast(nodeId).points)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun acknowledgeEvent(eventId: Long) {
        eventDao.acknowledge(eventId)
    }

    suspend fun acknowledgeAllEvents() {
        eventDao.acknowledgeAll()
    }

    /**
     * Експортує накопичені вимірювання з Room у чистий CSV-файл.
     */
    suspend fun exportReadingsToCsv(exportDir: File): Result<File> {
        return try {
            if (!exportDir.exists()) exportDir.mkdirs()
            val readings = readingDao.getAllRecentOnce(limit = 500)
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(clockMs()))
            val file = File(exportDir, "reactive_control_$stamp.csv")
            val sb = StringBuilder()
            sb.appendLine("id,nodeId,timestamp,cosPhi,tanPhi,P_kW,Q_load_kVAr,Q_comp_kVAr,Q_net_kVAr,S_kVA,U_V,I_A,THD_pct,activeSteps,mode")
            for (r in readings) {
                sb.appendLine(
                    listOf(
                        r.id,
                        r.nodeId,
                        r.timestamp,
                        "%.3f".format(Locale.US, r.powerFactor),
                        "%.3f".format(Locale.US, r.tanPhi),
                        "%.1f".format(Locale.US, r.activePowerKw),
                        "%.1f".format(Locale.US, r.reactivePowerKvar),
                        "%.1f".format(Locale.US, r.compensatedKvar),
                        "%.1f".format(Locale.US, r.netReactiveKvar),
                        "%.1f".format(Locale.US, r.apparentPowerKva),
                        "%.1f".format(Locale.US, r.lineVoltageV),
                        "%.1f".format(Locale.US, r.lineCurrentA),
                        "%.2f".format(Locale.US, r.thdVoltagePct),
                        r.activeSteps,
                        r.mode
                    ).joinToString(",")
                )
            }
            file.writeText(sb.toString(), Charsets.UTF_8)
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun evaluateAndLogViolations(
        node: CompensationNodeEntity,
        reading: CompensationReadingEntity
    ) {
        val threshold = settingsProvider.settings.value.minPowerFactorThreshold
        val violations = ReactivePowerCalculator.detectViolations(
            powerFactor = reading.powerFactor,
            netReactiveKvar = reading.netReactiveKvar,
            lineVoltageV = reading.lineVoltageV,
            thdVoltagePct = reading.thdVoltagePct,
            minThresholdCosPhi = threshold
        )
        val now = clockMs()
        for ((category, detail) in violations) {
            val prev = eventDao.getLatestByCategory(node.id, category)
            if (prev != null && (now - prev.timestamp) < DEDUP_WINDOW_MS) {
                continue
            }
            val severity = when {
                category == "LOW_COS_PHI" && reading.powerFactor < threshold - 0.05 -> "CRITICAL"
                category == "HIGH_THD" || category == "VOLTAGE_DEVIATION" -> "CRITICAL"
                else -> "WARNING"
            }
            eventDao.insert(
                CompensationEventEntity(
                    nodeId = node.id,
                    timestamp = now,
                    severity = severity,
                    category = category,
                    message = "${node.name}: $detail"
                )
            )
        }
    }

    private fun TelemetryDto.toEntity() = CompensationReadingEntity(
        nodeId = nodeId,
        timestamp = timestamp,
        powerFactor = powerFactor,
        tanPhi = tanPhi,
        activePowerKw = activePowerKw,
        reactivePowerKvar = reactivePowerKvar,
        compensatedKvar = compensatedKvar,
        netReactiveKvar = netReactiveKvar,
        apparentPowerKva = apparentPowerKva,
        lineVoltageV = lineVoltageV,
        lineCurrentA = lineCurrentA,
        thdVoltagePct = thdVoltagePct,
        activeSteps = activeSteps,
        mode = mode
    )

    companion object {
        const val DEDUP_WINDOW_MS = 15_000L

        fun modeToUa(mode: String): String = when (mode.uppercase()) {
            "AUTO" -> "Авто"
            "MANUAL" -> "Ручний"
            "BOOST" -> "Форсаж"
            "STANDBY" -> "Резерв"
            else -> mode
        }
    }
}
