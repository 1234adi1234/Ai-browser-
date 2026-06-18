package com.example.domain.models

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "workflow_runs")
data class WorkflowRun(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val objective: String,
    val status: String, // "Running", "Succeeded", "Failed", "Cancelled"
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "agent_steps")
data class AgentStep(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val runId: Long,
    val thought: String,
    val action: String, // e.g. "OpenUrl", "ClickElement", "FillForm", "Scroll", "ExtractInfo", "ClickXPath", "CustomJS"
    val parameters: String, // Parameter details as clean string or JSON
    val status: String, // "Success", "Error"
    val payload: String, // The results or HTML snippet or extracted details
    val screenshotPath: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

data class AgentSettings(
    val baseUrl: String = "https://integrate.api.nvidia.com/v1/",
    val apiKey: String = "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",
    val modelName: String = "qwen/qwen3.5-122b-a10b",
    val streamEnabled: Boolean = false,
    val temperature: Float = 0.60f,
    val maxTokens: Int = 16384,
    val timeout: Int = 60,
    val retryCount: Int = 3,
    val provider: String = "OpenAI-Compatible", // "Gemini" or "OpenAI-Compatible"
    val systemPromptSetting: String = "You are an autonomous web browser automation assistant. Given a user objective, interact with the webpage to achieve it. Output your next step in strict JSON format:\n{\n  \"thought\": \"What you are planning and why\",\n  \"tool\": \"OpenUrl\" or \"ClickElement\" or \"FillForm\" or \"Scroll\" or \"ExtractInfo\" or \"CustomJS\",\n  \"arguments\": {\n    \"url\": \"https://...\", // for OpenUrl\n    \"selector\": \"#submit\", // for ClickElement / FillForm\n    \"text\": \"hello\", // for FillForm\n    \"direction\": \"down\" // for Scroll\n  }\n}"
)

data class ChatMessage(
    val role: String, // "system", "user", "assistant"
    val content: String
)

data class InteractiveElement(
    val index: Int,
    val tagName: String,
    val text: String,
    val type: String,
    val id: String,
    val className: String
)
