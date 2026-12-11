package com.noir.viewer.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * Точка расширения: любой источник контента (ваш сервер, API, локальная папка)
 * реализует этот интерфейс и возвращает список тайтлов.
 */
interface ContentSource {
    val name: String
    suspend fun load(): List<Title>
}

/** Каталог из app/src/main/assets/catalog.json — работает офлайн. */
class AssetSource(
    private val context: Context,
    private val file: String = "catalog.json",
) : ContentSource {
    override val name = "Локальный каталог"

    override suspend fun load(): List<Title> = withContext(Dispatchers.IO) {
        val text = context.assets.open(file).bufferedReader().use { it.readText() }
        CatalogParser.parse(text)
    }
}

/** JSON-каталог по HTTPS-ссылке (тот же формат, что и catalog.json). */
class RemoteJsonSource(private val url: String) : ContentSource {
    override val name = url

    override suspend fun load(): List<Title> = withContext(Dispatchers.IO) {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("Accept", "application/json")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) error("Сервер ответил HTTP $code")
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            CatalogParser.parse(text)
        } finally {
            conn.disconnect()
        }
    }
}
