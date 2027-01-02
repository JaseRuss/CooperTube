package com.jaseruss.coopertube.data.remote

import java.io.File
import java.io.IOException
import java.security.DigestInputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import okhttp3.OkHttpClient
import okhttp3.Request

data class HttpResponse(val code: Int, val body: String)

class HttpClient(builder: OkHttpClient.Builder = OkHttpClient.Builder()) {
    private val client = builder
        .connectTimeout(15, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .build()

    /** Returns the response whatever its status code. Throws [IOException] if there is no response. */
    suspend fun get(url: String): HttpResponse = runInterruptible(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            // YouTube serves a different page layout to phones, and in the viewer's language
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)")
            .header("Accept-Language", "en")
            .build()
        client.newCall(request).execute().use { HttpResponse(it.code, it.body?.string().orEmpty()) }
    }

    /** Saves a file and returns its SHA-256 checksum. */
    suspend fun download(url: String, target: File): String = runInterruptible(Dispatchers.IO) {
        val patient = client.newBuilder().callTimeout(15, TimeUnit.MINUTES).build()
        patient.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (response.code != 200) throw IOException("The server answered with error ${response.code}")
            val sha256 = MessageDigest.getInstance("SHA-256")
            val body = response.body ?: throw IOException("The server sent nothing")
            DigestInputStream(body.byteStream(), sha256).use { from -> target.outputStream().use(from::copyTo) }
            sha256.digest().joinToString("") { "%02x".format(it) }
        }
    }

    /** Like [get], but anything other than a 200 is an error. */
    suspend fun getText(url: String): String {
        val response = get(url)
        if (response.code != 200) throw IOException("The server answered with error ${response.code}")
        return response.body
    }
}
