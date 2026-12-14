package com.jarvisos.assistant.ai

import com.google.gson.JsonObject
import com.google.gson.annotations.SerializedName

data class GeminiGenerateRequest(
    val contents: List<GeminiContent>,
    @SerializedName("system_instruction")
    val systemInstruction: GeminiContent? = null,
    val tools: List<GeminiTool>? = null,
    val generationConfig: GeminiGenerationConfig? = null
)

data class GeminiContent(
    val role: String? = null,
    val parts: List<GeminiPart>
)

data class GeminiPart(
    val text: String? = null,
    val functionCall: GeminiFunctionCall? = null,
    val functionResponse: GeminiFunctionResponse? = null
)

data class GeminiFunctionCall(
    val name: String,
    val args: JsonObject? = null
)

data class GeminiFunctionResponse(
    val name: String,
    val response: Map<String, Any?>
)

data class GeminiTool(
    @SerializedName("function_declarations")
    val functionDeclarations: List<GeminiFunctionDeclaration>
)

data class GeminiFunctionDeclaration(
    val name: String,
    val description: String,
    val parameters: GeminiSchema
)

data class GeminiSchema(
    val type: String,
    val description: String? = null,
    val properties: Map<String, GeminiSchema>? = null,
    val required: List<String>? = null,
    val enum: List<String>? = null
)

data class GeminiGenerationConfig(
    val temperature: Float = 0.2f,
    val maxOutputTokens: Int = 512
)

data class GeminiGenerateResponse(
    val candidates: List<GeminiCandidate>? = null,
    val error: GeminiApiError? = null
)

data class GeminiCandidate(
    val content: GeminiContent? = null,
    val finishReason: String? = null
)

data class GeminiApiError(
    val code: Int? = null,
    val message: String? = null,
    val status: String? = null
)
