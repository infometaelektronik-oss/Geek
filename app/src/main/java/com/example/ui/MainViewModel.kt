package com.example.ui

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiGeneratedTuning
import com.example.data.ai.AiTuningRepository
import com.example.data.local.AppDatabase
import com.example.data.local.DiagnosticLogEntity
import com.example.data.local.FirmwarePackageEntity
import com.example.data.local.GameProfileEntity
import com.example.data.local.KeyMappingEntity
import com.example.data.local.RecoilProfileEntity
import com.example.data.repository.ConverterRepository
import com.example.data.repository.PackageInspectionResult
import com.example.data.repository.UserPrefs
import com.example.hardware.ConverterInputMode
import com.example.hardware.HardwareScanResult
import com.example.hardware.InputModeController
import com.example.hardware.InputModeState
import com.example.hardware.PowerChargeMonitor
import com.example.hardware.PowerTelemetrySnapshot
import com.example.hardware.SystemDiagnosticsCollector
import com.example.hardware.SystemDiagnosticsSnapshot
import com.example.hardware.UsbHardwareScanner
import com.example.service.FloatingBarService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "MainViewModel"

sealed interface AiChatUiState {
    data object Idle : AiChatUiState
    data object Loading : AiChatUiState
    data class Streaming(val text: String) : AiChatUiState
    data class Success(val text: String) : AiChatUiState
    data class Error(val message: String) : AiChatUiState
}

sealed interface AiTuningUiState {
    data object Idle : AiTuningUiState
    data object Loading : AiTuningUiState
    data class Ready(val tuning: AiGeneratedTuning) : AiTuningUiState
    data class Error(val message: String) : AiTuningUiState
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getInstance(application)
    private val repository = ConverterRepository(application, db)
    private val aiRepository = AiTuningRepository()

    val userPrefs: StateFlow<UserPrefs> = repository.userPrefs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPrefs())

    val profiles: StateFlow<List<GameProfileEntity>> = repository.profiles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeMappings: StateFlow<List<KeyMappingEntity>> = userPrefs
        .map { it.activeProfileId }
        .distinctUntilChanged()
        .flatMapLatest { id ->
            if (id <= 0L) flowOf(emptyList()) else repository.observeMappings(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeRecoils: StateFlow<List<RecoilProfileEntity>> = userPrefs
        .map { it.activeProfileId }
        .distinctUntilChanged()
        .flatMapLatest { id ->
            if (id <= 0L) flowOf(emptyList()) else repository.observeRecoilProfiles(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val firmwarePackages: StateFlow<List<FirmwarePackageEntity>> = repository.firmwarePackages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val diagnosticLogs: StateFlow<List<DiagnosticLogEntity>> = repository.diagnosticLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val inputModeState: StateFlow<InputModeState> = InputModeController.state

    val powerTelemetry: StateFlow<PowerTelemetrySnapshot?> = PowerChargeMonitor
        .observeTelemetry(application)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _systemDiagnostics = MutableStateFlow(SystemDiagnosticsCollector.collect(application))
    val systemDiagnostics: StateFlow<SystemDiagnosticsSnapshot> = _systemDiagnostics.asStateFlow()

    private val _hardwareScan = MutableStateFlow(UsbHardwareScanner.scanAll(application))
    val hardwareScan: StateFlow<HardwareScanResult> = _hardwareScan.asStateFlow()

    private val _lastInspection = MutableStateFlow<PackageInspectionResult?>(null)
    val lastInspection: StateFlow<PackageInspectionResult?> = _lastInspection.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _aiChatState = MutableStateFlow<AiChatUiState>(AiChatUiState.Idle)
    val aiChatState: StateFlow<AiChatUiState> = _aiChatState.asStateFlow()

    private val _aiTuningState = MutableStateFlow<AiTuningUiState>(AiTuningUiState.Idle)
    val aiTuningState: StateFlow<AiTuningUiState> = _aiTuningState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            refreshSystemDiagnostics()
            InputModeController.refreshHidDevices(getApplication())
        }
        viewModelScope.launch {
            profiles.collect { list ->
                val activeId = userPrefs.value.activeProfileId
                val active = list.firstOrNull { it.id == activeId } ?: list.firstOrNull()
                if (active != null) {
                    InputModeController.updateActiveGame(active.gameName)
                }
            }
        }
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun refreshSystemDiagnostics() {
        val ctx = getApplication<Application>()
        _systemDiagnostics.value = SystemDiagnosticsCollector.collect(ctx)
        InputModeController.refreshHidDevices(ctx)
        _hardwareScan.value = UsbHardwareScanner.scanAll(ctx)
    }

    fun selectProfile(profile: GameProfileEntity) {
        viewModelScope.launch {
            repository.setActiveProfileId(profile.id)
            InputModeController.updateActiveGame(profile.gameName)
            repository.addLog("PROFILE", "INFO", "Aktif Profil: ${profile.gameName}", "Yoklama: ${profile.pollingRateHz}Hz, Aim: ${profile.aimSensitivity}")
        }
    }

    fun createNewProfile(
        gameName: String,
        packageName: String,
        category: String,
        aimSens: Float,
        adsSens: Float,
        pollingHz: Int
    ) {
        viewModelScope.launch {
            val id = repository.createGameProfile(
                gameName = gameName.trim(),
                packageName = packageName.trim().ifEmpty { "com.custom.game" },
                category = category.trim().ifEmpty { "Mobil Oyun" },
                description = "Ozel olusturulmus Xiaomi Mi Pad 6 (16:10) profili.",
                aimSensitivity = aimSens,
                adsSensitivity = adsSens,
                pollingRateHz = pollingHz
            )
            repository.addLog("PROFILE", "OK", "Yeni Oyun Profili Eklendi", "$gameName (ID: $id)")
            _statusBanner.value = "$gameName profili olusturuldu ve aktif edildi."
        }
    }

    fun updateProfileTuning(profile: GameProfileEntity) {
        viewModelScope.launch {
            repository.updateProfile(profile)
            _statusBanner.value = "${profile.gameName} hassasiyet ayarlari kaydedildi."
        }
    }

    fun updateKeyMapping(mapping: KeyMappingEntity) {
        viewModelScope.launch {
            repository.upsertKeyMapping(mapping)
        }
    }

    fun addKeyMapping(
        profileId: Long,
        keyCode: Int,
        keyLabel: String,
        actionName: String,
        triggerMode: String
    ) {
        viewModelScope.launch {
            repository.upsertKeyMapping(
                KeyMappingEntity(
                    profileId = profileId,
                    keyCode = keyCode,
                    keyLabel = keyLabel.uppercase().take(6),
                    actionName = actionName,
                    normX = 0.50f,
                    normY = 0.50f,
                    radiusDp = 28f,
                    triggerMode = triggerMode
                )
            )
            _statusBanner.value = "$keyLabel ($actionName) haritaya eklendi."
        }
    }

    fun deleteKeyMapping(id: Long) {
        viewModelScope.launch {
            repository.deleteKeyMapping(id)
        }
    }

    fun resetActiveMappings(profileId: Long) {
        viewModelScope.launch {
            repository.resetProfileMappingsToDeltaForceTemplate(profileId)
            _statusBanner.value = "Tus haritasi Mi Pad 6 sablonuna sifirlandi."
        }
    }

    fun updateRecoilProfile(recoil: RecoilProfileEntity) {
        viewModelScope.launch {
            repository.upsertRecoilProfile(recoil)
        }
    }

    fun addRecoilProfile(profileId: Long, weaponName: String, vertical: Float, horizontal: Float) {
        viewModelScope.launch {
            repository.upsertRecoilProfile(
                RecoilProfileEntity(
                    profileId = profileId,
                    weaponName = weaponName.trim(),
                    verticalStrength = vertical,
                    horizontalDrift = horizontal,
                    initialKickMs = 120,
                    tickIntervalMs = 16
                )
            )
            _statusBanner.value = "$weaponName sekmeme egrisi eklendi."
        }
    }

    fun deleteRecoilProfile(id: Long) {
        viewModelScope.launch {
            repository.deleteRecoilProfile(id)
        }
    }

    fun toggleF5InputMode(source: String) {
        InputModeController.toggleMode(source)
        val state = InputModeController.state.value
        viewModelScope.launch {
            repository.addLog(
                "MODE",
                "INFO",
                "Mod Gecisi ($source)",
                if (state.mode == ConverterInputMode.CURSOR_TYPING) {
                    "Klavye/Fare Yazi ve Imlec Moduna gecildi."
                } else {
                    "Oyun Haritasi Moduna donuldu (${state.activeGameName})."
                }
            )
        }
    }

    fun setFloatingBarEnabled(enabled: Boolean) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            repository.setFloatingBarDesired(enabled)
            if (enabled) {
                if (_systemDiagnostics.value.overlayPermissionGranted) {
                    FloatingBarService.start(ctx)
                    _statusBanner.value = "Floating Bar + Watchdog baslatildi."
                } else {
                    _statusBanner.value = "Once 'Diger uygulamalarin uzerinde goster' iznini verin."
                }
            } else {
                FloatingBarService.stop(ctx)
                _statusBanner.value = "Floating Bar durduruldu."
            }
            refreshSystemDiagnostics()
        }
    }

    fun setWatchdogEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setWatchdogEnabled(enabled)
        }
    }

    fun setMiPad144HzSync(enabled: Boolean) {
        viewModelScope.launch {
            repository.setMiPad144HzSync(enabled)
        }
    }

    fun setNoRecoilGlobal(enabled: Boolean) {
        InputModeController.setNoRecoilActive(enabled)
    }

    fun inspectLocalPackageUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val result = repository.inspectAndStageLocalPackage(uri)
                _lastInspection.value = result
                _statusBanner.value = "${result.fileName} incelendi ve cevrimdisi yuvaya hazirlandi."
            } catch (e: Exception) {
                Log.e(TAG, "Package inspect failed", e)
                _statusBanner.value = "Paket inceleme hatasi: ${e.localizedMessage}"
            }
        }
    }

    fun activateStagedFirmware(pkgId: Long) {
        viewModelScope.launch {
            repository.activateStagedFirmware(pkgId)
            _statusBanner.value = "Cevrimdisi paket Slot A olarak aktiflestirildi."
        }
    }

    fun rollbackFirmwareToV12() {
        viewModelScope.launch {
            repository.rollbackToSafeV12()
            _statusBanner.value = "v1.2 / 1200 guvenli rollback yuvasi geri yuklendi."
        }
    }

    fun readUsbDescriptor(deviceName: String): String? {
        val hex = UsbHardwareScanner.readUsbDescriptorHex(getApplication(), deviceName)
        if (hex != null) {
            viewModelScope.launch {
                repository.addLog("ADB", "OK", "USB Descriptor Okundu", "$deviceName -> ${hex.take(96)}...")
            }
        }
        return hex
    }

    suspend fun buildSupportExportJson(): String {
        refreshSystemDiagnostics()
        return repository.exportFullSupportBundleJson(_systemDiagnostics.value.toKeyValueMap())
    }

    fun importBackupUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val jsonText = getApplication<Application>().contentResolver
                    .openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: throw IllegalStateException("Dosya okunamadi.")
                val count = repository.importProfilesFromJson(jsonText)
                _statusBanner.value = "$count oyun profili yedekten geri yuklendi."
            } catch (e: Exception) {
                Log.e(TAG, "Backup import failed", e)
                _statusBanner.value = "Yedek ice aktarma hatasi: ${e.localizedMessage}"
            }
        }
    }

    fun clearDiagnosticLogs() {
        viewModelScope.launch {
            repository.clearLogs()
        }
    }

    fun recordLog(category: String, severity: String, title: String, details: String) {
        viewModelScope.launch {
            repository.addLog(category, severity, title, details)
        }
    }

    fun askAiAssistant(question: String) {
        if (question.isBlank()) return
        viewModelScope.launch {
            _aiChatState.value = AiChatUiState.Loading
            refreshSystemDiagnostics()
            val ctxSummary = _systemDiagnostics.value.toContextPromptText()
            try {
                var latest = ""
                aiRepository.streamDiagnosticAdvice(question.trim(), ctxSummary).collect { partial ->
                    latest = partial
                    _aiChatState.value = AiChatUiState.Streaming(partial)
                }
                _aiChatState.value = AiChatUiState.Success(latest)
                repository.addLog("AI", "OK", "AI Tani Yaniti", question.take(80))
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI chat timed out", e)
                _aiChatState.value = AiChatUiState.Error("Yapay zeka yaniti 60 saniye icinde zaman asimina ugradi.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI chat failed", e)
                _aiChatState.value = AiChatUiState.Error(
                    e.localizedMessage ?: "Firebase AI Logic cagrisi basarisiz oldu."
                )
            }
        }
    }

    fun generateAiGameTuning(gameName: String, playstyle: String, weapon: String) {
        if (gameName.isBlank()) return
        viewModelScope.launch {
            _aiTuningState.value = AiTuningUiState.Loading
            try {
                val tuning = aiRepository.generateStructuredGameTuning(
                    gameName = gameName.trim(),
                    playstyle = playstyle.trim().ifEmpty { "Dengeli" },
                    preferredWeapon = weapon.trim().ifEmpty { "Ana Taarruz Tufegi" }
                )
                _aiTuningState.value = AiTuningUiState.Ready(tuning)
                repository.addLog("AI", "OK", "AI Profil Uretildi: ${tuning.gameName}", tuning.tacticalNotes)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI tuning timed out", e)
                _aiTuningState.value = AiTuningUiState.Error("AI profil uretimi zaman asimina ugradi.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI tuning failed", e)
                _aiTuningState.value = AiTuningUiState.Error(
                    e.localizedMessage ?: "AI profil uretimi basarisiz."
                )
            }
        }
    }

    fun applyAiTuningToProfile(tuning: AiGeneratedTuning) {
        viewModelScope.launch {
            val active = profiles.value.firstOrNull { it.id == userPrefs.value.activeProfileId }
            if (active != null && active.gameName.equals(tuning.gameName, ignoreCase = true)) {
                repository.updateProfile(
                    active.copy(
                        aimSensitivity = tuning.recommendedAimSensitivity,
                        adsSensitivity = tuning.recommendedAdsSensitivity,
                        pollingRateHz = tuning.recommendedPollingHz
                    )
                )
                repository.upsertRecoilProfile(
                    RecoilProfileEntity(
                        profileId = active.id,
                        weaponName = "${tuning.weaponName} (AI)",
                        verticalStrength = tuning.verticalStrength,
                        horizontalDrift = tuning.horizontalDrift,
                        initialKickMs = tuning.initialKickMs,
                        tickIntervalMs = 16
                    )
                )
                _statusBanner.value = "${active.gameName} icin AI ayarlari uygulandi."
            } else {
                val newId = repository.createGameProfile(
                    gameName = tuning.gameName,
                    packageName = "com.ai.tuned.${tuning.gameName.lowercase().replace(" ", "")}",
                    category = "AI Optimize",
                    description = tuning.tacticalNotes,
                    aimSensitivity = tuning.recommendedAimSensitivity,
                    adsSensitivity = tuning.recommendedAdsSensitivity,
                    pollingRateHz = tuning.recommendedPollingHz
                )
                repository.upsertRecoilProfile(
                    RecoilProfileEntity(
                        profileId = newId,
                        weaponName = "${tuning.weaponName} (AI)",
                        verticalStrength = tuning.verticalStrength,
                        horizontalDrift = tuning.horizontalDrift,
                        initialKickMs = tuning.initialKickMs,
                        tickIntervalMs = 16
                    )
                )
                _statusBanner.value = "Yeni AI destekli '${tuning.gameName}' profili olusturuldu."
            }
        }
    }
}
