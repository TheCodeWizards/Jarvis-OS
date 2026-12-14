package com.jarvisos.assistant.ai

import com.jarvisos.assistant.actions.PhoneActionEngine
import com.jarvisos.assistant.config.SettingsRepository
import com.jarvisos.assistant.model.ActionExecutionResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class JarvisBrain(
    private val settingsRepository: SettingsRepository,
    actionEngine: PhoneActionEngine,
    private val apiService: GeminiApiService = GeminiApiService.create()
) {
    private val toolRegistry = ToolRegistry(actionEngine)
    private val offlineParser = OfflineCommandParser(actionEngine)

    data class BrainStepEvent(
        val toolName: String,
        val argsSummary: String,
        val result: ActionExecutionResult
    )

    data class BrainReply(
        val spokenResponse: String,
        val steps: List<BrainStepEvent>,
        val usedOfflineFallback: Boolean
    )

    suspend fun processCommand(
        userText: String,
        onToolExecuted: ((BrainStepEvent) -> Unit)? = null
    ): BrainReply = withContext(Dispatchers.IO) {
        val cleanedText = userText.trim().replace(
            Regex("""^(?:hey|ok|hi|hello)?\s*jarvis[\s,:\-]*""", RegexOption.IGNORE_CASE),
            ""
        ).trim().ifEmpty { userText.trim() }

        val currentSettings = settingsRepository.settings.value
        if (!currentSettings.hasValidApiKey) {
            val offline = offlineParser.parseAndExecute(cleanedText)
            val step = BrainStepEvent(offline.toolName, cleanedText, offline.result)
            onToolExecuted?.invoke(step)
            return@withContext BrainReply(
                spokenResponse = offline.result.summary,
                steps = if (offline.handled) listOf(step) else emptyList(),
                usedOfflineFallback = true
            )
        }

        val conversation = mutableListOf(
            GeminiContent(
                role = "user",
                parts = listOf(GeminiPart(text = cleanedText))
            )
        )
        val systemInstruction = GeminiContent(
            parts = listOf(GeminiPart(text = SYSTEM_PROMPT))
        )
        val tools = listOf(GeminiTool(functionDeclarations = toolRegistry.declarations()))
        val executedSteps = mutableListOf<BrainStepEvent>()

        try {
            repeat(MAX_TOOL_TURNS) {
                val request = GeminiGenerateRequest(
                    contents = conversation,
                    systemInstruction = systemInstruction,
                    tools = tools,
                    generationConfig = GeminiGenerationConfig(temperature = 0.2f, maxOutputTokens = 400)
                )

                val httpResponse = apiService.generateContent(
                    model = currentSettings.modelName,
                    apiKey = currentSettings.apiKey,
                    request = request
                )

                if (!httpResponse.isSuccessful) {
                    val errBody = httpResponse.errorBody()?.string()?.take(240).orEmpty()
                    val fallback = offlineParser.parseAndExecute(userText)
                    if (fallback.handled) {
                        val step = BrainStepEvent(fallback.toolName, userText, fallback.result)
                        onToolExecuted?.invoke(step)
                        return@withContext BrainReply(
                            spokenResponse = "${fallback.result.summary} (Gemini API ${httpResponse.code()}, used offline parser)",
                            steps = listOf(step),
                            usedOfflineFallback = true
                        )
                    }
                    return@withContext BrainReply(
                        spokenResponse = "Gemini API error ${httpResponse.code()}: ${errBody.ifBlank { httpResponse.message() }}",
                        steps = executedSteps,
                        usedOfflineFallback = false
                    )
                }

                val body = httpResponse.body()
                val modelContent = body?.candidates?.firstOrNull()?.content
                if (modelContent == null || modelContent.parts.isEmpty()) {
                    val msg = body?.error?.message ?: "Empty response from Gemini."
                    return@withContext BrainReply(msg, executedSteps, false)
                }

                conversation.add(GeminiContent(role = "model", parts = modelContent.parts))

                val functionCalls = modelContent.parts.mapNotNull { it.functionCall }
                if (functionCalls.isEmpty()) {
                    val replyText = modelContent.parts
                        .mapNotNull { it.text }
                        .joinToString("\n")
                        .trim()
                        .ifBlank {
                            executedSteps.lastOrNull()?.result?.summary ?: "Done."
                        }
                    return@withContext BrainReply(
                        spokenResponse = replyText,
                        steps = executedSteps,
                        usedOfflineFallback = false
                    )
                }

                val responseParts = mutableListOf<GeminiPart>()
                for (call in functionCalls) {
                    val result = toolRegistry.execute(call)
                    val step = BrainStepEvent(
                        toolName = call.name,
                        argsSummary = call.args?.toString() ?: "{}",
                        result = result
                    )
                    executedSteps.add(step)
                    onToolExecuted?.invoke(step)

                    responseParts.add(
                        GeminiPart(
                            functionResponse = GeminiFunctionResponse(
                                name = call.name,
                                response = buildMap {
                                    put("success", result.success)
                                    put("summary", result.summary)
                                    result.data.forEach { (k, v) -> put(k, v) }
                                }
                            )
                        )
                    )
                }

                conversation.add(
                    GeminiContent(
                        role = "function",
                        parts = responseParts
                    )
                )
            }

            BrainReply(
                spokenResponse = executedSteps.lastOrNull()?.result?.summary ?: "Actions completed.",
                steps = executedSteps,
                usedOfflineFallback = false
            )
        } catch (e: Exception) {
            val fallback = offlineParser.parseAndExecute(userText)
            if (fallback.handled) {
                val step = BrainStepEvent(fallback.toolName, userText, fallback.result)
                onToolExecuted?.invoke(step)
                BrainReply(
                    spokenResponse = "${fallback.result.summary} (Offline fallback: ${e.message})",
                    steps = listOf(step),
                    usedOfflineFallback = true
                )
            } else {
                BrainReply(
                    spokenResponse = "Network or AI error: ${e.message ?: "Unknown error"}",
                    steps = executedSteps,
                    usedOfflineFallback = false
                )
            }
        }
    }

    companion object {
        private const val MAX_TOOL_TURNS = 4

        private const val SYSTEM_PROMPT = """
You are JARVIS-OS, a fast, ultra-capable personal Android voice assistant.
The user speaks in English, Hindi, or Hinglish (e.g., "Mummy ko call karo", "YouTube pe Arijit chalao", "Play Store se Spotify install karo", "WhatsApp pe Rahul ko hi bhejo").
Always call the appropriate device control tool(s) immediately when the user wants an action performed on their phone.
Important tool rules:
- When the user wants to search Google or look something up on the web (e.g. "search on Google", "search weather"), ALWAYS call web_search(query). Do NOT call open_app("Google") for searches.
- For multi-step requests ("do this, then do this"), execute the tools sequentially until all steps are completed.
- If the user asks about what is currently on screen or asks to click/type/scroll on the current screen, call ui_read_screen first if needed, then ui_click_node / ui_type_text / ui_scroll.
Keep your final spoken reply concise (1-2 natural sentences) in the same language style the user used.
"""
    }
}
