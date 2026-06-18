package com.example.presentation.viewmodel

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.database.AppDatabase
import com.example.data.repository.WorkflowRepository
import com.example.domain.agent.AiExecutionService
import com.example.domain.agent.AgentExecutionEngine
import com.example.domain.browser.BrowserController
import com.example.domain.models.AgentSettings
import com.example.domain.models.WorkflowRun
import com.example.domain.models.AgentStep
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class BrowserAgentViewModel(application: Application) : AndroidViewModel(application) {

    private val sharedPrefs = application.getSharedPreferences("browser_agent_prefs", Context.MODE_PRIVATE)

    // Domain components
    val browserController = BrowserController()
    val repository: WorkflowRepository
    private val aiService = AiExecutionService()
    private val agentEngine: AgentExecutionEngine

    // State flows
    private val _settings = MutableStateFlow(AgentSettings())
    val settings: StateFlow<AgentSettings> = _settings.asStateFlow()

    // Active Automation tracking
    private val _currentRunId = MutableStateFlow<Long?>(null)
    val currentRunId: StateFlow<Long?> = _currentRunId.asStateFlow()

    private val _objectiveInput = MutableStateFlow("")
    val objectiveInput: StateFlow<String> = _objectiveInput.asStateFlow()

    val engineStatus: StateFlow<AgentExecutionEngine.EngineStatus>

    // Database listing flows
    val historicalRuns: StateFlow<List<WorkflowRun>>

    init {
        val db = AppDatabase.getDatabase(application)
        repository = WorkflowRepository(db.runDao(), db.stepDao())
        
        agentEngine = AgentExecutionEngine(
            context = application.applicationContext,
            repository = repository,
            browserController = browserController,
            aiService = aiService
        )
        
        engineStatus = agentEngine.engineStatus

        historicalRuns = repository.allRuns.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        loadSettings()
    }

    // --- Settings Storage ---

    private fun loadSettings() {
        val provider = sharedPrefs.getString("provider", "OpenAI-Compatible") ?: "OpenAI-Compatible"
        val modelName = sharedPrefs.getString("modelName", "qwen/qwen3.5-122b-a10b") ?: "qwen/qwen3.5-122b-a10b"
        val baseUrl = sharedPrefs.getString("baseUrl", "https://integrate.api.nvidia.com/v1/") ?: "https://integrate.api.nvidia.com/v1/"
        val apiKey = sharedPrefs.getString("apiKey", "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") ?: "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"
        val temperature = sharedPrefs.getFloat("temperature", 0.60f)
        val maxTokens = sharedPrefs.getInt("maxTokens", 16384)
        val timeout = sharedPrefs.getInt("timeout", 60)
        val retryCount = sharedPrefs.getInt("retryCount", 3)
        val systemPrompt = sharedPrefs.getString("systemPrompt", _settings.value.systemPromptSetting) ?: _settings.value.systemPromptSetting

        _settings.value = AgentSettings(
            baseUrl = baseUrl,
            apiKey = apiKey,
            modelName = modelName,
            temperature = temperature,
            maxTokens = maxTokens,
            timeout = timeout,
            retryCount = retryCount,
            provider = provider,
            systemPromptSetting = systemPrompt
        )
    }

    fun updateSettings(newSettings: AgentSettings) {
        _settings.value = newSettings
        sharedPrefs.edit().apply {
            putString("provider", newSettings.provider)
            putString("modelName", newSettings.modelName)
            putString("baseUrl", newSettings.baseUrl)
            putString("apiKey", newSettings.apiKey)
            putFloat("temperature", newSettings.temperature)
            putInt("maxTokens", newSettings.maxTokens)
            putInt("timeout", newSettings.timeout)
            putInt("retryCount", newSettings.retryCount)
            putString("systemPrompt", newSettings.systemPromptSetting)
            apply()
        }
    }

    // --- Input Updates ---

    fun updateObjective(input: String) {
        _objectiveInput.value = input
    }

    // --- Automation Actions ---

    fun startAutomationRun(objective: String) {
        if (objective.trim().isBlank()) return
        if (agentEngine.isRunning()) return

        viewModelScope.launch {
            // 1. Create Run in Database
            val nextRun = WorkflowRun(
                objective = objective,
                status = "Running"
            )
            val runId = repository.insertRun(nextRun)
            _currentRunId.value = runId

            // 2. Clear previous browser automation state and cache if needed, or start with custom Url
            // To provide a clean sandbox, we keep cookies or support session persistence as requested!
            
            // 3. Fire engine sequence
            agentEngine.startRun(runId, objective, _settings.value)
        }
    }

    fun cancelActiveAutomation() {
        val runId = _currentRunId.value
        if (runId != null) {
            agentEngine.cancelRun(runId)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearAllRuns()
            _currentRunId.value = null
        }
    }

    fun deleteHistoricalRun(runId: Long) {
        viewModelScope.launch {
            repository.deleteRun(runId)
            if (_currentRunId.value == runId) {
                _currentRunId.value = null
            }
        }
    }

    // --- Live steps of current or historical run ---
    fun getStepsForRun(runId: Long): Flow<List<AgentStep>> {
        return repository.getStepsForRun(runId)
    }

    // --- Browser Helpers ---

    fun resetBrowserSandbox() {
        browserController.clearCacheAndCookies(getApplication())
        browserController.loadUrl("https://www.google.com")
    }

    override fun onCleared() {
        super.onCleared()
        browserController.unbindWebView()
    }
}
