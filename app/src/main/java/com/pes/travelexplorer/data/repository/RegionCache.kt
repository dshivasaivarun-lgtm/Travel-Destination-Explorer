package com.pes.travelexplorer.data.repository

import com.google.gson.Gson
import com.pes.travelexplorer.data.model.AdministrativeDivision
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/** Region lists rarely change, so they are kept in memory and, once [directory] is set, on disk. */
class RegionCache(
    var directory: File? = null,
    private val maxAgeMillis: Long = 30L * 24 * 60 * 60 * 1000,
    private val now: () -> Long = System::currentTimeMillis
) {
    private data class Entry(val savedAt: Long, val regions: List<AdministrativeDivision>)

    private val memory = ConcurrentHashMap<String, Entry>()
    private val gson = Gson()

    fun fresh(countryCode: String): List<AdministrativeDivision>? =
        entry(countryCode)?.takeIf { now() - it.savedAt < maxAgeMillis }?.regions

    /** Any cached list, however old: the offline fallback. */
    fun any(countryCode: String): List<AdministrativeDivision>? = entry(countryCode)?.regions

    fun put(countryCode: String, regions: List<AdministrativeDivision>) {
        // An empty answer is not cached, so a temporary gap upstream is asked for again.
        if (regions.isEmpty()) return
        val entry = Entry(now(), regions)
        memory[countryCode] = entry
        runCatching { file(countryCode)?.writeText(gson.toJson(entry)) }
    }

    private fun entry(countryCode: String): Entry? = memory[countryCode] ?: runCatching {
        file(countryCode)?.takeIf { it.exists() }
            ?.let { gson.fromJson(it.readText(), Entry::class.java) }
            ?.also { memory[countryCode] = it }
    }.getOrNull()

    private fun file(countryCode: String): File? =
        directory?.let { it.mkdirs(); File(it, "$countryCode.json") }

    companion object {
        val shared = RegionCache()
    }
}
