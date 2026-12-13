package tech.rimolde.partydrop.net

import org.json.JSONObject
import tech.rimolde.partydrop.BuildConfig
import tech.rimolde.partydrop.Constants
import tech.rimolde.partydrop.core.Release
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** GitHub's releases API and file downloads. Blocking: call off the UI thread. */
object GitHub {
    private const val TIMEOUT_MS = 20_000
    private val userAgent = "partydrop-droid/${BuildConfig.VERSION_NAME}"

    /** The latest final release of [repo] ("owner/name"). Pre-releases are skipped by GitHub. */
    fun latestRelease(repo: String): Release {
        val json = JSONObject(get("${Constants.API_BASE}/repos/$repo/releases/latest"))
        val assets = json.optJSONArray("assets")
        val list = buildList {
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val a = assets.getJSONObject(i)
                    add(Release.Asset(a.optString("name"), a.optString("browser_download_url"), a.optString("digest")))
                }
            }
        }
        return Release(json.getString("tag_name"), list)
    }

    /** Downloads [url] to [dest] through a temporary file next to it. */
    fun download(url: String, dest: File) {
        val tmp = File(dest.parentFile, dest.name + ".part")
        open(url).let { conn ->
            try {
                conn.inputStream.use { input -> tmp.outputStream().use { input.copyTo(it) } }
            } finally {
                conn.disconnect()
            }
        }
        if (!tmp.renameTo(dest)) {
            tmp.delete()
            throw IOException("couldn't save ${dest.name}")
        }
    }

    private fun get(url: String): String {
        val conn = open(url)
        try {
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun open(url: String): HttpURLConnection {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = TIMEOUT_MS
        conn.readTimeout = TIMEOUT_MS
        conn.instanceFollowRedirects = true
        conn.setRequestProperty("User-Agent", userAgent)
        if (url.startsWith(Constants.API_BASE)) conn.setRequestProperty("Accept", "application/vnd.github+json")
        val code = conn.responseCode
        if (code !in 200..299) {
            conn.disconnect()
            throw IOException(
                when (code) {
                    403, 429 -> "GitHub is rate-limiting this network (HTTP $code); try again later"
                    404 -> "not found on GitHub (HTTP 404)"
                    else -> "GitHub answered HTTP $code"
                },
            )
        }
        return conn
    }
}
