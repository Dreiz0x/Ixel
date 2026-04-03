package com.ixel.viewer.data

import com.ixel.contracts.*
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.engine.okhttp.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class IxelApiClient @Inject constructor() {

    private val baseUrl: String = com.ixel.viewer.BuildConfig.API_BASE_URL

    private val client = HttpClient(OkHttp) {
        install(ContentNegotiation) {
            json(Json {
                ignoreUnknownKeys = true
                isLenient = true
            })
        }
    }

    suspend fun getHealth(): HealthResponse =
        client.get("$baseUrl/health").body()

    suspend fun getProjects(): List<ProjectRecord> =
        client.get("$baseUrl/projects").body()

    suspend fun getProject(id: String): ProjectRecord =
        client.get("$baseUrl/projects/$id").body()

    suspend fun ingestProject(name: String, rootPath: String): ProjectRecord =
        client.post("$baseUrl/projects/ingest") {
            contentType(ContentType.Application.Json)
            setBody(IngestRequest(name = name, rootPath = rootPath))
        }.body()

    suspend fun indexProject(id: String): ProjectRecord =
        client.post("$baseUrl/projects/$id/index").body()

    suspend fun reindexProject(id: String): ProjectRecord =
        client.post("$baseUrl/projects/$id/reindex").body()

    suspend fun getGraph(id: String): GraphResponse =
        client.get("$baseUrl/projects/$id/graph").body()

    suspend fun getTree(id: String): List<Map<String, Any>> =
        client.get("$baseUrl/projects/$id/tree").body()

    suspend fun getIssues(id: String): List<IssueRecord> =
        client.get("$baseUrl/projects/$id/issues").body()

    suspend fun getDiff(id: String): DiffRecord =
        client.get("$baseUrl/projects/$id/diff").body()

    suspend fun getBalance(id: String): BalanceResponse =
        client.get("$baseUrl/projects/$id/balance").body()
}
