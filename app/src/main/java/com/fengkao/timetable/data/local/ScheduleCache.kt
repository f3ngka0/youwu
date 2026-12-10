package com.fengkao.timetable.data.local

import android.content.Context
import com.fengkao.timetable.data.model.CachedSchedule
import com.fengkao.timetable.data.TermSpec
import com.fengkao.timetable.data.TermCalculator
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** 课表本地缓存（应用私有目录 JSON 文件），保证离线可看、秒开 */
class ScheduleCache(directory: File) {
    constructor(context: Context) : this(context.filesDir)

    private val file: File = File(directory, "schedule_cache.json")
    private val terms = File(directory, "schedule_terms")
    private val json = Json { ignoreUnknownKeys = true }
    private var latestLoaded = false
    private var latestCache: CachedSchedule? = null
    private val termCache = HashMap<TermSpec, CachedSchedule?>()

    @Synchronized fun save(schedule: CachedSchedule): Boolean {
        val encoded = json.encodeToString(CachedSchedule.serializer(), schedule)
        // Preserve the pre-v1.5 single-file cache before replacing it with a new semester.
        if (file.exists() && latestCache == null) {
            val legacy = read(file)
            if (legacy != null) {
                val previousFile = File(terms, "${legacy.xnm}_${legacy.term}.json")
                if (!previousFile.exists()) writeAtomically(previousFile,
                    json.encodeToString(CachedSchedule.serializer(), legacy))
            }
        }
        val latest = load()
        val spec = TermSpec(schedule.xnm, schedule.term)
        val newerOrSame = TermCalculator.shouldReplaceLatest(
            latest?.let { TermSpec(it.xnm, it.term) }, spec)
        writeAtomically(File(terms, "${schedule.xnm}_${schedule.term}.json"), encoded)
        termCache[spec] = schedule
        if (newerOrSame) {
            writeAtomically(file, encoded)
            latestCache = schedule
            latestLoaded = true
        }
        return newerOrSame
    }

    @Synchronized fun load(): CachedSchedule? {
        if (latestLoaded) return latestCache
        val main = read(file)
        // 先按文件名 rank 筛出最高学期文件，避免冷启动时把历史所有学期 JSON 全反序列化一遍
        val termFiles = terms.listFiles().orEmpty()
        var bestTermFile: File? = null
        var bestRank = Int.MIN_VALUE
        val unparsedFiles = mutableListOf<File>()
        for (f in termFiles) {
            val parts = f.nameWithoutExtension.split('_')
            val xnm = parts.getOrNull(0)?.toIntOrNull()
            val term = parts.getOrNull(1)?.toIntOrNull()
            if (xnm != null && term != null) {
                val r = TermSpec(xnm, term).rank
                if (r > bestRank) {
                    bestRank = r
                    bestTermFile = f
                }
            } else {
                unparsedFiles += f
            }
        }
        val candidates = ArrayList<CachedSchedule>(3)
        if (main != null) candidates += main
        bestTermFile?.let(::read)?.let { candidates += it }
        for (f in unparsedFiles) read(f)?.let { candidates += it }
        val result = candidates.maxWithOrNull(compareBy<CachedSchedule>({ TermSpec(it.xnm, it.term).rank }, { it.fetchedAt }))
        latestCache = result
        latestLoaded = true
        if (result != null) termCache[TermSpec(result.xnm, result.term)] = result
        return result
    }

    @Synchronized fun load(term: TermSpec): CachedSchedule? {
        if (term in termCache) return termCache[term]
        val loaded = read(File(terms, "${term.xnm}_${term.term}.json"))
            ?: load()?.takeIf { it.xnm == term.xnm && it.term == term.term }
        termCache[term] = loaded
        return loaded
    }

    private fun read(target: File): CachedSchedule? = runCatching {
        if (!target.exists()) null else json.decodeFromString(CachedSchedule.serializer(), target.readText())
    }.getOrNull()

    private fun writeAtomically(target: File, text: String) {
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeText(text)
        try {
            Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } catch (_: java.nio.file.AtomicMoveNotSupportedException) {
            Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    @Synchronized fun clear() {
        latestLoaded = false
        latestCache = null
        termCache.clear()
        runCatching { file.delete() }
        runCatching { terms.deleteRecursively() }
    }
}
