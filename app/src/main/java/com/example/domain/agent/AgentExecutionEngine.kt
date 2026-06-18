package com.example.domain.agent

import android.content.Context
import android.util.Log
import com.example.data.repository.WorkflowRepository
import com.example.domain.browser.BrowserController
import com.example.domain.models.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicBoolean

class AgentExecutionEngine(
    private val context: Context,
    private val repository: WorkflowRepository,
    private val browserController: BrowserController,
    private val aiService: AiExecutionService
) {

    private val isRunningFlag = AtomicBoolean(false)
    private var job: Job? = null

    private val _engineStatus = MutableStateFlow<EngineStatus>(EngineStatus.Idle)
    val engineStatus: StateFlow<EngineStatus> = _engineStatus.asStateFlow()

    private val assistantHistory = mutableListOf<ChatMessage>()

    sealed interface EngineStatus {
        object Idle : EngineStatus
        data class Running(val step: Int, val description: String) : EngineStatus
        data class Success(val summary: String) : EngineStatus
        data class Failure(val error: String) : EngineStatus
        object Cancelled : EngineStatus
    }

    fun isRunning(): Boolean = isRunningFlag.get()

    fun startRun(runId: Long, objective: String, settings: AgentSettings) {
        if (isRunningFlag.getAndSet(true)) {
            Log.w("AgentEngine", "Engine is already running a task!")
            return
        }

        job = CoroutineScope(Dispatchers.Default).launch {
            try {
                _engineStatus.value = EngineStatus.Running(1, "Starting automations...")
                executeLoop(runId, objective, settings)
            } catch (e: CancellationException) {
                _engineStatus.value = EngineStatus.Cancelled
                Log.d("AgentEngine", "Task cancelled")
            } catch (e: Exception) {
                _engineStatus.value = EngineStatus.Failure(e.localizedMessage ?: "Unexpected error")
                Log.e("AgentEngine", "Error executing: ${e.localizedMessage}")
                
                // Update run status in DB
                repository.getRunById(runId)?.let { run ->
                    repository.updateRun(run.copy(status = "Failed"))
                }
            } finally {
                isRunningFlag.set(false)
            }
        }
    }

    fun cancelRun(runId: Long) {
        if (isRunningFlag.get()) {
            job?.cancel()
            _engineStatus.value = EngineStatus.Cancelled
            isRunningFlag.set(false)
            CoroutineScope(Dispatchers.IO).launch {
                repository.getRunById(runId)?.let { run ->
                    repository.updateRun(run.copy(status = "Cancelled"))
                }
            }
        }
    }

    private suspend fun executeLoop(
        runId: Long,
        objective: String,
        settings: AgentSettings
    ) {
        assistantHistory.clear()
        
        // Add introductory guideline message
        assistantHistory.add(
            ChatMessage(
                role = "system",
                content = settings.systemPromptSetting
            )
        )

        var finished = false
        var currentStep = 1
        val maxSteps = 15

        // Update run status in DB to Running
        repository.getRunById(runId)?.let { run ->
            repository.updateRun(run.copy(status = "Running"))
        }

        while (!finished && currentStep <= maxSteps) {
            if (!isRunningFlag.get()) {
                throw CancellationException("Cancelled by user")
            }

            _engineStatus.value = EngineStatus.Running(currentStep, "Analyzing webpage elements...")

            // 1. Wait for page load
            waitForPageLoad()

            // 2. Fetch DOM interactive elements
            val webElements = suspendCancellableCoroutine<List<InteractiveElement>> { continuation ->
                browserController.getInteractiveMap { list ->
                    if (continuation.isActive) {
                        continuation.resume(list, null)
                    }
                }
            }

            // 3. Formulate the state prompt
            val currentWebUrl = browserController.currentUrl.value
            val currentWebTitle = browserController.pageTitle.value

            val stateString = formatStatePrompt(objective, currentWebUrl, currentWebTitle, webElements)
            
            // Log the user context in standard history
            assistantHistory.add(ChatMessage(role = "user", content = stateString))

            _engineStatus.value = EngineStatus.Running(currentStep, "AI thinking with provider: ${settings.provider}...")

            // 4. Request the AI's next move
            val aiResponse = aiService.generateNextStep(assistantHistory, settings)
            Log.d("AgentEngine", "AI Raw Output: $aiResponse")

            // Append to history so AI can track progress
            assistantHistory.add(ChatMessage(role = "assistant", content = aiResponse))

            // 5. Parse the action block
            val cleanJson = extractJsonBlock(aiResponse)
            var parsedThought = "Executing automation step..."
            var parsedTool = "Unknown"
            var parsedArgs = JSONObject()

            try {
                val jsonObject = JSONObject(cleanJson)
                parsedThought = jsonObject.optString("thought", "Acting on page elements.")
                parsedTool = jsonObject.optString("tool", "Unknown")
                parsedArgs = jsonObject.optJSONObject("arguments") ?: JSONObject()
            } catch (e: Exception) {
                // Formatting error, retry recovery info
                Log.e("AgentEngine", "Failed to parse JSON: ${e.localizedMessage}. Content: $cleanJson")
                saveFailedStep(runId, currentStep, "Invalid AI formatting", "Action parsing failed", e.localizedMessage ?: "No JSON found")
                
                // Prompt user to fix
                assistantHistory.add(
                    ChatMessage(
                        role = "user",
                        content = "ERROR: Your output is not valid JSON. Please reply with only the raw JSON block template. Do not include conversational wrapper text."
                    )
                )
                currentStep++
                continue
            }

            // Report visual progress of thought
            _engineStatus.value = EngineStatus.Running(currentStep, parsedThought)

            // Let the UI updates process
            delay(1000)

            // 6. Execute Tool
            val (status, resultPayload) = runTool(parsedTool, parsedArgs)

            // 7. Capture screenshot post-action
            val screenshotPath = suspendCancellableCoroutine<String?> { continuation ->
                browserController.captureScreenshot(context) { path ->
                    if (continuation.isActive) {
                        continuation.resume(path, null)
                    }
                }
            }

            // 8. Log step to Room database
            val stepRecord = AgentStep(
                runId = runId,
                thought = parsedThought,
                action = parsedTool,
                parameters = parsedArgs.toString(2),
                status = if (status) "Success" else "Error",
                payload = resultPayload,
                screenshotPath = screenshotPath
            )
            repository.insertStep(stepRecord)

            // End logic indicators
            if (parsedTool.equals("NoActionNeeded", ignoreCase = true) || parsedTool.equals("Finish", ignoreCase = true) || resultPayload.contains("No further action")) {
                finished = true
                _engineStatus.value = EngineStatus.Success("Completed workflow successfully!")
                repository.getRunById(runId)?.let { run ->
                    repository.updateRun(run.copy(status = "Succeeded"))
                }
                break
            }

            // Check step overflow
            if (currentStep >= maxSteps) {
                _engineStatus.value = EngineStatus.Failure("Max step limit reached ($maxSteps)")
                repository.getRunById(runId)?.let { run ->
                    repository.updateRun(run.copy(status = "Failed"))
                }
                break
            }

            currentStep++
            delay(1500) // Brief delay to let animations settle
        }
    }

    private suspend fun waitForPageLoad() {
        var count = 0
        while (browserController.isLoading.value && count < 80) {
            delay(100)
            count++
        }
    }

    private fun formatStatePrompt(
        objective: String,
        url: String,
        title: String,
        elements: List<InteractiveElement>
    ): String {
        val elementsMap = StringBuilder()
        if (elements.isEmpty()) {
            elementsMap.append("(No interactive buttons or text inputs were parsed on this viewport.)\n")
        } else {
            elements.forEach { el ->
                elementsMap.append("- [index:${el.index}] <${el.tagName}> id=\"${el.id}\" text=\"${el.text}\" type=\"${el.type}\"\n")
            }
        }

        return """
            GOAL OBJECTIVE: $objective
            
            CURRENT WEBPAGE DATA:
            URL: $url
            Title: $title
            
            INTERACTIVE ELEMENTS CURRENTLY ON PAGE:
            $elementsMap
            
            Suggest and execute your next browser automation action. Return only the strict JSON block.
            If the page meets the final objective or you cannot find any appropriate elements, call tool: "Finish" or "NoActionNeeded".
        """.trimIndent()
    }

    private suspend fun runTool(tool: String, args: JSONObject): Pair<Boolean, String> {
        return withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { continuation ->
                when (tool.lowercase()) {
                    "openurl" -> {
                        val url = args.optString("url", "https://google.com")
                        browserController.loadUrl(url)
                        continuation.resume(Pair(true, "Loaded URL: $url"), null)
                    }
                    "clickelement" -> {
                        val selector = args.optString("selector", "")
                        browserController.clickElement(selector) { success, msg ->
                            continuation.resume(Pair(success, msg), null)
                        }
                    }
                    "fillform" -> {
                        val selector = args.optString("selector", "")
                        val text = args.optString("text", "")
                        browserController.fillForm(selector, text) { success, msg ->
                            continuation.resume(Pair(success, msg), null)
                        }
                    }
                    "scroll" -> {
                        val direction = args.optString("direction", "down")
                        browserController.scroll(direction) { success, msg ->
                            continuation.resume(Pair(success, msg), null)
                        }
                    }
                    "customjs" -> {
                        val code = args.optString("code", "")
                        browserController.executeJs(code) { result ->
                            continuation.resume(Pair(true, "Executed JavaScript result: $result"), null)
                        }
                    }
                    "extractinfo" -> {
                        // Gather layout text info
                        browserController.executeJs("document.body.innerText") { text ->
                            val parsedText = text.removePrefix("\"").removeSuffix("\"").trim()
                            val snippet = if (parsedText.length > 500) parsedText.substring(0, 500) + "..." else parsedText
                            continuation.resume(Pair(true, "Extracted text snippet: $snippet"), null)
                        }
                    }
                    "finish", "noactionneeded" -> {
                        continuation.resume(Pair(true, "Automation complete. Goal succeeded!"), null)
                    }
                    else -> {
                        continuation.resume(Pair(false, "Unknown tool: $tool"), null)
                    }
                }
            }
        }
    }

    private fun saveFailedStep(runId: Long, stepNum: Int, thought: String, action: String, errorMsg: String) {
        CoroutineScope(Dispatchers.IO).launch {
            repository.insertStep(
                AgentStep(
                    runId = runId,
                    thought = thought,
                    action = action,
                    parameters = "",
                    status = "Error",
                    payload = errorMsg
                )
            )
        }
    }

    private fun extractJsonBlock(input: String): String {
        val startIndex = input.indexOf('{')
        val endIndex = input.lastIndexOf('}')
        if (startIndex != -1 && endIndex != -1 && endIndex > startIndex) {
            return input.substring(startIndex, endIndex + 1)
        }
        return input
    }
}
