package com.antigravity.client.data

import android.content.Context
import android.content.Intent
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class AntigravityRepository {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val mediaType = "application/json; charset=utf-8".toMediaType()

    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun checkHealth(baseUrl: String): Result<HealthResponse> = runCatching {
        withContext(Dispatchers.IO) {
            val req = Request.Builder().url("${baseUrl.trimEnd('/')}/api/health").get().build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                json.decodeFromString<HealthResponse>(body)
            }
        }
    }

    suspend fun getModels(baseUrl: String): Result<ModelsResponse> = runCatching {
        withContext(Dispatchers.IO) {
            val req = Request.Builder().url("${baseUrl.trimEnd('/')}/api/models").get().build()
            client.newCall(req).execute().use { resp ->
                json.decodeFromString<ModelsResponse>(resp.body?.string().orEmpty())
            }
        }
    }

    suspend fun getAgents(baseUrl: String): Result<AgentsResponse> = runCatching {
        withContext(Dispatchers.IO) {
            val req = Request.Builder().url("${baseUrl.trimEnd('/')}/api/agents").get().build()
            client.newCall(req).execute().use { resp ->
                json.decodeFromString<AgentsResponse>(resp.body?.string().orEmpty())
            }
        }
    }

    suspend fun listFiles(baseUrl: String, dir: String): Result<FilesResponse> = runCatching {
        withContext(Dispatchers.IO) {
            val encoded = URLEncoder.encode(dir, "UTF-8")
            val req = Request.Builder().url("${baseUrl.trimEnd('/')}/api/files?dir=$encoded").get().build()
            client.newCall(req).execute().use { resp ->
                json.decodeFromString<FilesResponse>(resp.body?.string().orEmpty())
            }
        }
    }

    suspend fun getDiff(baseUrl: String, cwd: String): Result<DiffResponse> = runCatching {
        withContext(Dispatchers.IO) {
            val encoded = URLEncoder.encode(cwd, "UTF-8")
            val req = Request.Builder().url("${baseUrl.trimEnd('/')}/api/diff?cwd=$encoded").get().build()
            client.newCall(req).execute().use { resp ->
                json.decodeFromString<DiffResponse>(resp.body?.string().orEmpty())
            }
        }
    }

    suspend fun getSessions(baseUrl: String): Result<SessionsResponse> = runCatching {
        withContext(Dispatchers.IO) {
            val req = Request.Builder().url("${baseUrl.trimEnd('/')}/api/sessions").get().build()
            client.newCall(req).execute().use { resp ->
                json.decodeFromString<SessionsResponse>(resp.body?.string().orEmpty())
            }
        }
    }

    suspend fun getSettings(baseUrl: String): Result<SettingsEnvelope> = runCatching {
        withContext(Dispatchers.IO) {
            val req = Request.Builder().url("${baseUrl.trimEnd('/')}/api/settings").get().build()
            client.newCall(req).execute().use { resp ->
                json.decodeFromString<SettingsEnvelope>(resp.body?.string().orEmpty())
            }
        }
    }

    suspend fun saveSettings(baseUrl: String, settings: JsonObject): Result<SettingsEnvelope> = runCatching {
        withContext(Dispatchers.IO) {
            val payload = buildJsonObject { put("settings", settings) }
            val req = Request.Builder()
                .url("${baseUrl.trimEnd('/')}/api/settings")
                .post(payload.toString().toRequestBody(mediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                json.decodeFromString<SettingsEnvelope>(resp.body?.string().orEmpty())
            }
        }
    }

    suspend fun runSlashCommand(
        baseUrl: String,
        command: String,
        cwd: String,
        conversationId: String
    ): Result<SlashResponse> = runCatching {
        withContext(Dispatchers.IO) {
            val payload = buildJsonObject {
                put("command", command)
                put("cwd", cwd)
                put("conversationId", conversationId)
            }
            val req = Request.Builder()
                .url("${baseUrl.trimEnd('/')}/api/slash")
                .post(payload.toString().toRequestBody(mediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                json.decodeFromString<SlashResponse>(resp.body?.string().orEmpty())
            }
        }
    }

    suspend fun cancelRun(baseUrl: String, runId: String) {
        runCatching {
            withContext(Dispatchers.IO) {
                val payload = buildJsonObject { put("runId", runId) }
                val req = Request.Builder()
                    .url("${baseUrl.trimEnd('/')}/api/chat/cancel")
                    .post(payload.toString().toRequestBody(mediaType))
                    .build()
                client.newCall(req).execute().close()
            }
        }
    }

    fun streamChat(baseUrl: String, request: ChatStreamRequest): Flow<StreamEvent> = flow {
        val bodyStr = json.encodeToString(request)
        val req = Request.Builder()
            .url("${baseUrl.trimEnd('/')}/api/chat/stream")
            .post(bodyStr.toRequestBody(mediaType))
            .build()

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                emit(StreamEvent.Error("Bridge HTTP ${resp.code}"))
                return@use
            }
            val source = resp.body?.source() ?: return@use
            while (!source.exhausted()) {
                val line = source.readUtf8Line() ?: break
                if (!line.startsWith("data: ")) continue
                val payload = line.removePrefix("data: ").trim()
                val obj = runCatching { json.parseToJsonElement(payload).jsonObject }.getOrNull() ?: continue
                when (obj["type"]?.jsonPrimitive?.contentOrNull) {
                    "meta" -> emit(
                        StreamEvent.Meta(
                            runId = obj["runId"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                            command = obj["command"]?.jsonPrimitive?.contentOrNull.orEmpty()
                        )
                    )
                    "delta" -> emit(StreamEvent.Delta(obj["text"]?.jsonPrimitive?.contentOrNull.orEmpty()))
                    "stderr" -> emit(StreamEvent.ToolInfo(obj["text"]?.jsonPrimitive?.contentOrNull.orEmpty()))
                    "error" -> emit(StreamEvent.Error(obj["message"]?.jsonPrimitive?.contentOrNull ?: "Unknown error"))
                    "agy_event" -> {
                        val evt = obj["event"]?.jsonObject
                        val evtType = evt?.get("type")?.jsonPrimitive?.contentOrNull.orEmpty()
                        val text = evt?.get("delta")?.jsonPrimitive?.contentOrNull
                            ?: evt?.get("text")?.jsonPrimitive?.contentOrNull
                            ?: evt?.get("content")?.jsonPrimitive?.contentOrNull
                        if (!text.isNullOrEmpty()) {
                            emit(StreamEvent.Delta(text))
                        } else if (evtType.isNotEmpty()) {
                            val toolName = evt?.get("tool")?.jsonPrimitive?.contentOrNull
                                ?: evt?.get("name")?.jsonPrimitive?.contentOrNull
                                ?: evtType
                            emit(StreamEvent.ToolInfo("[$evtType] $toolName"))
                        }
                    }
                    "done" -> emit(
                        StreamEvent.Done(
                            code = obj["code"]?.jsonPrimitive?.intOrNull ?: 0,
                            conversationId = obj["conversationId"]?.jsonPrimitive?.contentOrNull.orEmpty()
                        )
                    )
                }
            }
        }
    }.flowOn(Dispatchers.IO)
}

object TermuxLauncher {
    fun launchUbuntuBridge(context: Context, distroName: String = "ubuntu"): Result<Unit> = runCatching {
        val intent = Intent("com.termux.RUN_COMMAND").apply {
            setClassName("com.termux", "com.termux.app.RunCommandService")
            putExtra("com.termux.RUN_COMMAND_PATH", "/data/data/com.termux/files/usr/bin/proot-distro")
            putExtra(
                "com.termux.RUN_COMMAND_ARGUMENTS",
                arrayOf("login", distroName, "--", "python3", "/root/agy-bridge/agy_bridge.py")
            )
            putExtra("com.termux.RUN_COMMAND_WORKDIR", "/data/data/com.termux/files/home")
            putExtra("com.termux.RUN_COMMAND_BACKGROUND", true)
            putExtra("com.termux.RUN_COMMAND_SESSION_ACTION", "0")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
    }
}
