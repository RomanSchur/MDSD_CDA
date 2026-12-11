package com.example.rgr_23

import com.example.rgr_23.data.local.AppSettings
import com.example.rgr_23.data.local.SettingsProvider
import com.example.rgr_23.data.local.dao.CompensationEventDao
import com.example.rgr_23.data.local.dao.CompensationNodeDao
import com.example.rgr_23.data.local.dao.CompensationReadingDao
import com.example.rgr_23.data.local.entity.CompensationEventEntity
import com.example.rgr_23.data.local.entity.CompensationNodeEntity
import com.example.rgr_23.data.local.entity.CompensationReadingEntity
import com.example.rgr_23.data.remote.ApiClientProvider
import com.example.rgr_23.data.remote.CompensationApiService
import com.example.rgr_23.data.remote.dto.ControlCommandRequest
import com.example.rgr_23.data.remote.dto.ForecastPointDto
import com.example.rgr_23.data.remote.dto.ForecastResponseDto
import com.example.rgr_23.data.remote.dto.NodeDto
import com.example.rgr_23.data.remote.dto.TelemetryDto
import com.example.rgr_23.data.repository.CompensationRepository
import com.example.rgr_23.ui.viewmodel.MonitorViewModel
import com.example.rgr_23.ui.viewmodel.NodesViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class CompensationIntegrationTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun syncNodesFromServer_updatesLocalDaoAndPreservesActive() = runTest {
        val nodeDao = FakeNodeDao()
        val repo = buildRepository(nodeDao = nodeDao)
        repo.ensureSeedData()

        val result = repo.syncNodesFromServer()
        assertTrue(result.isSuccess)
        assertEquals(2, result.getOrThrow())
        assertEquals("ukrm-1", nodeDao.getActive()?.id)
    }

    @Test
    fun pollTelemetry_lowPowerFactor_logsAlarmWith15sDeduplication() = runTest {
        var now = 100_000L
        val eventDao = FakeEventDao()
        val api = FakeApiService(nextPowerFactor = 0.82)
        val repo = buildRepository(eventDao = eventDao, api = api, clock = { now })
        repo.ensureSeedData()

        // Перше опитування -> створює тривогу LOW_COS_PHI
        assertTrue(repo.pollActiveNodeTelemetry().isSuccess)
        assertEquals(1, eventDao.items.value.size)
        assertEquals("CRITICAL", eventDao.items.value.first().severity)

        // Через 5 с (< 15 с) -> дедуплікація, нових подій не додано
        now += 5_000L
        assertTrue(repo.pollActiveNodeTelemetry().isSuccess)
        assertEquals(1, eventDao.items.value.size)

        // Через 16 с (> 15 с) -> фіксується нова подія
        now += 16_000L
        assertTrue(repo.pollActiveNodeTelemetry().isSuccess)
        assertEquals(2, eventDao.items.value.size)
    }

    @Test
    fun pollTelemetry_whenServerOffline_returnsFailureWithoutCrashing() = runTest {
        val api = FakeApiService(shouldFail = true)
        val repo = buildRepository(api = api)
        repo.ensureSeedData()

        val res = repo.pollActiveNodeTelemetry()
        assertTrue(res.isFailure)
    }

    @Test
    fun exportReadingsToCsv_createsValidCsvFileWithHeaderAndRows() = runTest {
        val repo = buildRepository()
        repo.ensureSeedData()
        repo.pollActiveNodeTelemetry()

        val csvRes = repo.exportReadingsToCsv(tempFolder.root)
        assertTrue(csvRes.isSuccess)
        val file = csvRes.getOrThrow()
        assertTrue(file.exists())
        val lines = file.readLines()
        assertTrue(lines.first().startsWith("id,nodeId,timestamp,cosPhi"))
        assertTrue(lines.size >= 2)
    }

    @Test
    fun monitorAndNodesViewModels_handleControlAndNodeAddition() = runTest {
        val nodeDao = FakeNodeDao()
        val repo = buildRepository(nodeDao = nodeDao)

        val nodesVm = NodesViewModel(repo)
        advanceUntilIdle()
        assertTrue(nodesVm.addNode("ТП-410 Новий цех", "АУКРМ-0.4-150", "150", "6", "400"))
        advanceUntilIdle()
        assertTrue(nodeDao.getAllOnce().any { it.name == "ТП-410 Новий цех" })
        assertFalse(nodesVm.addNode("", "АУКРМ", "-5", "0", "400"))

        val monitorVm = MonitorViewModel(repo, startPolling = false)
        advanceUntilIdle()
        monitorVm.refreshNow()
        advanceUntilIdle()
        assertTrue(monitorVm.uiState.first { it.activeNode != null }.activeNode != null)
    }

    private fun buildRepository(
        nodeDao: FakeNodeDao = FakeNodeDao(),
        readingDao: FakeReadingDao = FakeReadingDao(),
        eventDao: FakeEventDao = FakeEventDao(),
        api: FakeApiService = FakeApiService(),
        clock: () -> Long = { 1_700_000_000_000L }
    ): CompensationRepository {
        val settings = FakeSettingsProvider()
        val apiProvider = object : ApiClientProvider {
            override fun getService(baseUrl: String): CompensationApiService = api
        }
        return CompensationRepository(nodeDao, readingDao, eventDao, settings, apiProvider, clock)
    }

    // --- In-memory Fakes ---

    private class FakeSettingsProvider : SettingsProvider {
        private val _settings = MutableStateFlow(AppSettings())
        override val settings: StateFlow<AppSettings> = _settings.asStateFlow()
        override fun setServerUrl(url: String) { _settings.value = _settings.value.copy(serverUrl = url) }
        override fun setMinPowerFactorThreshold(threshold: Double) { _settings.value = _settings.value.copy(minPowerFactorThreshold = threshold) }
        override fun setPollIntervalSeconds(seconds: Int) { _settings.value = _settings.value.copy(pollIntervalSeconds = seconds) }
        override fun setDarkTheme(enabled: Boolean) { _settings.value = _settings.value.copy(darkTheme = enabled) }
    }

    private class FakeNodeDao : CompensationNodeDao {
        private val data = MutableStateFlow<List<CompensationNodeEntity>>(emptyList())
        override fun observeAll(): Flow<List<CompensationNodeEntity>> = data
        override fun observeActive(): Flow<CompensationNodeEntity?> = data.map { list -> list.firstOrNull { it.isActive } }
        override suspend fun getActive(): CompensationNodeEntity? = data.value.firstOrNull { it.isActive }
        override suspend fun getAllOnce(): List<CompensationNodeEntity> = data.value
        override suspend fun count(): Int = data.value.size
        override suspend fun upsert(node: CompensationNodeEntity) {
            data.value = data.value.filterNot { it.id == node.id } + node
        }
        override suspend fun upsertAll(nodes: List<CompensationNodeEntity>) {
            val map = data.value.associateBy { it.id }.toMutableMap()
            nodes.forEach { map[it.id] = it }
            data.value = map.values.toList()
        }
        override suspend fun clearActiveFlags() {
            data.value = data.value.map { it.copy(isActive = false) }
        }
        override suspend fun markActive(nodeId: String) {
            data.value = data.value.map { if (it.id == nodeId) it.copy(isActive = true) else it }
        }
        override suspend fun updateMode(nodeId: String, mode: String) {
            data.value = data.value.map { if (it.id == nodeId) it.copy(mode = mode) else it }
        }
        override suspend fun deleteInactiveById(nodeId: String): Int {
            val before = data.value.size
            data.value = data.value.filterNot { it.id == nodeId && !it.isActive }
            return before - data.value.size
        }
    }

    private class FakeReadingDao : CompensationReadingDao {
        private var seq = 1L
        private val data = MutableStateFlow<List<CompensationReadingEntity>>(emptyList())
        override fun observeLatestForNode(nodeId: String): Flow<CompensationReadingEntity?> =
            data.map { list -> list.filter { it.nodeId == nodeId }.maxByOrNull { it.timestamp } }
        override fun observeRecentForNode(nodeId: String, limit: Int): Flow<List<CompensationReadingEntity>> =
            data.map { list -> list.filter { it.nodeId == nodeId }.sortedByDescending { it.timestamp }.take(limit) }
        override suspend fun getAllRecentOnce(limit: Int): List<CompensationReadingEntity> =
            data.value.sortedByDescending { it.timestamp }.take(limit)
        override suspend fun insert(reading: CompensationReadingEntity): Long {
            val id = seq++
            data.value = data.value + reading.copy(id = id)
            return id
        }
        override suspend fun trimOldReadings(nodeId: String, keepCount: Int) { /* no-op */ }
    }

    private class FakeEventDao : CompensationEventDao {
        private var seq = 1L
        val items = MutableStateFlow<List<CompensationEventEntity>>(emptyList())
        override fun observeAll(): Flow<List<CompensationEventEntity>> = items
        override suspend fun getLatestByCategory(nodeId: String, category: String): CompensationEventEntity? =
            items.value.filter { it.nodeId == nodeId && it.category == category }.maxByOrNull { it.timestamp }
        override suspend fun insert(event: CompensationEventEntity): Long {
            val id = seq++
            items.value = listOf(event.copy(id = id)) + items.value
            return id
        }
        override suspend fun acknowledge(eventId: Long) {
            items.value = items.value.map { if (it.id == eventId) it.copy(acknowledged = true) else it }
        }
        override suspend fun acknowledgeAll() {
            items.value = items.value.map { it.copy(acknowledged = true) }
        }
    }

    private class FakeApiService(
        private val shouldFail: Boolean = false,
        private val nextPowerFactor: Double = 0.96
    ) : CompensationApiService {
        override suspend fun getNodes(): List<NodeDto> {
            if (shouldFail) throw IOException("Offline")
            return listOf(
                NodeDto("ukrm-1", "ТП-104 Цех", "АУКРМ-0.4-300", 300.0, 12, 400.0, "AUTO"),
                NodeDto("ukrm-2", "ТП-218 Насосна", "АУКРМ-0.4-200", 200.0, 8, 400.0, "AUTO")
            )
        }
        override suspend fun getTelemetry(nodeId: String): TelemetryDto {
            if (shouldFail) throw IOException("Offline")
            return TelemetryDto(
                nodeId = nodeId,
                timestamp = 1_700_000_000_000L,
                powerFactor = nextPowerFactor,
                tanPhi = 0.29,
                activePowerKw = 240.0,
                reactivePowerKvar = 200.0,
                compensatedKvar = 150.0,
                netReactiveKvar = 50.0,
                apparentPowerKva = 245.0,
                lineVoltageV = 399.0,
                lineCurrentA = 354.0,
                thdVoltagePct = 3.1,
                activeSteps = 6,
                totalSteps = 12,
                mode = "AUTO"
            )
        }
        override suspend fun sendControl(nodeId: String, command: ControlCommandRequest): TelemetryDto {
            if (shouldFail) throw IOException("Offline")
            return getTelemetry(nodeId).copy(mode = command.mode, activeSteps = command.manualSteps ?: 6)
        }
        override suspend fun getForecast(nodeId: String): ForecastResponseDto {
            if (shouldFail) throw IOException("Offline")
            return ForecastResponseDto(
                nodeId = nodeId,
                points = listOf(ForecastPointDto("14:00", 210.0, 6, 0.96, "LOW"))
            )
        }
    }
}
