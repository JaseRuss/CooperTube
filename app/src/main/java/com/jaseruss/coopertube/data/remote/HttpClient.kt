package com.jaseruss.coopertube.data.remote

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import okhttp3.OkHttpClient
import okhttp3.Request

data class HttpResponse(val code: Int, val body: String)

class HttpClient {
    private val client = OkHttpClient.Builder()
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

    /** Like [get], but anything other than a 200 is an error. */
    suspend fun getText(url: String): String {
        val response = get(url)
        if (response.code != 200) throw IOException("The server answered with error ${response.code}")
        return response.body
    }
}
