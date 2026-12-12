package com.example.data.update

import com.example.BuildConfig
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

@JsonClass(generateAdapter = true)
data class GitHubRepoMetaDto(
    @Json(name = "default_branch") val defaultBranch: String = "main",
    @Json(name = "private") val isPrivate: Boolean = false
)

@JsonClass(generateAdapter = true)
data class RepoVersionDto(
    @Json(name = "versionCode") val versionCode: Int = 0,
    @Json(name = "versionName") val versionName: String = "",
    @Json(name = "apkUrl") val apkUrl: String? = null,
    @Json(name = "notes") val notes: String? = null
)

@JsonClass(generateAdapter = true)
data class GitHubReleaseDto(
    @Json(name = "tag_name") val tagName: String,
    @Json(name = "name") val name: String? = null,
    @Json(name = "body") val body: String? = null,
    @Json(name = "html_url") val htmlUrl: String,
    @Json(name = "assets") val assets: List<GitHubAssetDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class GitHubAssetDto(
    @Json(name = "name") val name: String,
    @Json(name = "browser_download_url") val browserDownloadUrl: String,
    @Json(name = "size") val size: Long = 0L
)

data class AppUpdateInfo(
    val tagName: String,
    val releaseTitle: String,
    val notes: String,
    val downloadUrl: String,
    val apkFileName: String?,
    val apkSizeBytes: Long?
)

data class UpdateCheckResult(
    val remoteVersionName: String,
    val availableUpdate: AppUpdateInfo?
)

class GitHubUpdateChecker {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val repoMetaAdapter = moshi.adapter(GitHubRepoMetaDto::class.java)
    private val repoVersionAdapter = moshi.adapter(RepoVersionDto::class.java)
    private val releaseAdapter = moshi.adapter(GitHubReleaseDto::class.java)

    suspend fun checkLatestRelease(): Result<UpdateCheckResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val repoMetaResult = fetchRepoMetadata()
                if (repoMetaResult.isFailure) {
                    val err = repoMetaResult.exceptionOrNull()
                    if (err is HttpStatusException && err.statusCode == HttpURLConnection.HTTP_NOT_FOUND) {
                        throw IllegalStateException(
                            "No se pudo acceder a $GITHUB_OWNER/$GITHUB_REPO. Verifica que el repositorio exista y sea Público en GitHub."
                        )
                    }
                    val rawFallback = tryRawBranches(listOf("main", "master"))
                    if (rawFallback != null) return@runCatching rawFallback
                    throw (err ?: IllegalStateException("No se pudo conectar con GitHub."))
                }

                val defaultBranch = repoMetaResult.getOrThrow().defaultBranch.ifBlank { "main" }
                val branchesToTry = listOf(defaultBranch, "main", "master").distinct()

                val candidates = mutableListOf<RemoteCandidate>()

                for (branch in branchesToTry) {
                    fetchVersionJsonFromRaw(branch).getOrNull()?.let { dto ->
                        candidates.add(candidateFromRepoJson(dto, branch))
                    }
                    fetchVersionJsonFromApi(branch).getOrNull()?.let { dto ->
                        candidates.add(candidateFromRepoJson(dto, branch))
                    }
                    if (candidates.isNotEmpty()) break
                }

                fetchLatestReleaseCandidate().getOrNull()?.let { releaseCandidate ->
                    candidates.add(releaseCandidate)
                }

                if (candidates.isEmpty()) {
                    throw IllegalStateException(
                        "El repositorio es accesible, pero aún no tiene subido version.json en GitHub. Exporta los cambios actuales."
                    )
                }

                val newest = candidates.maxWithOrNull { a, b -> compareCandidates(a, b) }!!
                val isNewer = newest.versionCode > BuildConfig.VERSION_CODE ||
                    isRemoteVersionNewer(newest.versionName, BuildConfig.VERSION_NAME)

                UpdateCheckResult(
                    remoteVersionName = newest.versionName.ifBlank { newest.versionCode.toString() },
                    availableUpdate = if (isNewer) newest.toAppUpdateInfo() else null
                )
            }
        }

    private fun tryRawBranches(branches: List<String>): UpdateCheckResult? {
        for (branch in branches) {
            val raw = fetchVersionJsonFromRaw(branch).getOrNull() ?: continue
            val candidate = candidateFromRepoJson(raw, branch)
            val isNewer = candidate.versionCode > BuildConfig.VERSION_CODE ||
                isRemoteVersionNewer(candidate.versionName, BuildConfig.VERSION_NAME)
            return UpdateCheckResult(
                remoteVersionName = candidate.versionName.ifBlank { candidate.versionCode.toString() },
                availableUpdate = if (isNewer) candidate.toAppUpdateInfo() else null
            )
        }
        return null
    }

    private fun candidateFromRepoJson(remote: RepoVersionDto, branch: String): RemoteCandidate {
        val rawPath = remote.apkUrl?.trim().orEmpty()
        val resolvedUrl = when {
            rawPath.startsWith("http://") || rawPath.startsWith("https://") -> rawPath
            rawPath.isNotBlank() ->
                "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/raw/$branch/${rawPath.trimStart('/')}"
            else ->
                "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/raw/$branch/scr/Canasta-debug.apk"
        }
        val displayVersion = remote.versionName.ifBlank { remote.versionCode.toString() }
        return RemoteCandidate(
            versionCode = remote.versionCode,
            versionName = displayVersion,
            title = "Versión $displayVersion",
            notes = remote.notes?.trim().orEmpty(),
            downloadUrl = resolvedUrl,
            apkFileName = "Canasta-debug.apk",
            apkSizeBytes = null
        )
    }

    private fun compareCandidates(a: RemoteCandidate, b: RemoteCandidate): Int {
        if (a.versionName != b.versionName) {
            if (isRemoteVersionNewer(a.versionName, b.versionName)) return 1
            if (isRemoteVersionNewer(b.versionName, a.versionName)) return -1
        }
        return a.versionCode.compareTo(b.versionCode)
    }

    private fun fetchRepoMetadata(): Result<GitHubRepoMetaDto> = runCatching {
        val url = "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO"
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 10_000
            useCaches = false
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "Canasta-Android-App")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw HttpStatusException(code)
            val bodyText = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            repoMetaAdapter.fromJson(bodyText)
                ?: throw IllegalStateException("Respuesta inválida de GitHub.")
        } finally {
            connection.disconnect()
        }
    }

    private fun fetchVersionJsonFromApi(branch: String): Result<RepoVersionDto> = runCatching {
        val url =
            "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/contents/version.json?ref=$branch"
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 10_000
            useCaches = false
            setRequestProperty("Accept", "application/vnd.github.raw+json")
            setRequestProperty("Cache-Control", "no-cache")
            setRequestProperty("User-Agent", "Canasta-Android-App")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw HttpStatusException(code)
            val bodyText = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            repoVersionAdapter.fromJson(bodyText)
                ?: throw IllegalStateException("El archivo version.json está vacío.")
        } finally {
            connection.disconnect()
        }
    }

    private fun fetchVersionJsonFromRaw(branch: String): Result<RepoVersionDto> = runCatching {
        val ts = System.currentTimeMillis()
        val url =
            "https://raw.githubusercontent.com/$GITHUB_OWNER/$GITHUB_REPO/$branch/version.json?ts=$ts"
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 10_000
            useCaches = false
            setRequestProperty("Cache-Control", "no-cache")
            setRequestProperty("User-Agent", "Canasta-Android-App")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw HttpStatusException(code)
            val bodyText = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            repoVersionAdapter.fromJson(bodyText)
                ?: throw IllegalStateException("El archivo version.json está vacío.")
        } finally {
            connection.disconnect()
        }
    }

    private fun fetchLatestReleaseCandidate(): Result<RemoteCandidate> = runCatching {
        val endpoint = "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "Canasta-Android-App")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw HttpStatusException(code)
            val bodyText = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val release = releaseAdapter.fromJson(bodyText)
                ?: throw IllegalStateException("Respuesta vacía de GitHub.")

            val apkAsset = release.assets.firstOrNull {
                it.name.endsWith(".apk", ignoreCase = true)
            }

            val cleanVersion = release.tagName.trim().removePrefix("v").removePrefix("V")
            RemoteCandidate(
                versionCode = 0,
                versionName = cleanVersion,
                title = release.name?.takeIf { it.isNotBlank() } ?: release.tagName,
                notes = release.body?.trim().orEmpty(),
                downloadUrl = apkAsset?.browserDownloadUrl ?: release.htmlUrl,
                apkFileName = apkAsset?.name,
                apkSizeBytes = apkAsset?.size
            )
        } finally {
            connection.disconnect()
        }
    }

    private data class RemoteCandidate(
        val versionCode: Int,
        val versionName: String,
        val title: String,
        val notes: String,
        val downloadUrl: String,
        val apkFileName: String?,
        val apkSizeBytes: Long?
    ) {
        fun toAppUpdateInfo() = AppUpdateInfo(
            tagName = "v$versionName",
            releaseTitle = title,
            notes = notes,
            downloadUrl = downloadUrl,
            apkFileName = apkFileName,
            apkSizeBytes = apkSizeBytes
        )
    }

    private class HttpStatusException(val statusCode: Int) :
        IllegalStateException("HTTP $statusCode")

    companion object {
        const val GITHUB_OWNER = "stevejim553-ui"
        const val GITHUB_REPO = "canasta"

        fun isRemoteVersionNewer(remoteTag: String, currentVersion: String): Boolean {
            val remoteParts = extractVersionParts(remoteTag)
            val currentParts = extractVersionParts(currentVersion)
            if (remoteParts.isEmpty() || currentParts.isEmpty()) {
                return remoteTag.trim().removePrefix("v").removePrefix("V") !=
                    currentVersion.trim().removePrefix("v").removePrefix("V")
            }
            val maxLen = maxOf(remoteParts.size, currentParts.size)
            for (i in 0 until maxLen) {
                val r = remoteParts.getOrElse(i) { 0 }
                val c = currentParts.getOrElse(i) { 0 }
                if (r > c) return true
                if (r < c) return false
            }
            return false
        }

        private fun extractVersionParts(version: String): List<Int> {
            val stripped = version.trim()
                .removePrefix("v")
                .removePrefix("V")
                .substringBefore('-')
                .substringBefore('+')
            return stripped.split('.')
                .mapNotNull { segment ->
                    Regex("^\\d+").find(segment.trim())?.value?.toIntOrNull()
                }
        }
    }
}
