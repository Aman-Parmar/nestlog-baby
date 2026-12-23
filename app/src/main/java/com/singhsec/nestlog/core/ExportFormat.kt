package com.singhsec.nestlog.core

/**
 * Hand-rolled JSON/CSV export+import (no JSON library dependency).
 * Format version 1. Import tolerates missing optional fields.
 */
object ExportFormat {

    data class Bundle(
        val children: List<ChildData>,
        val entries: List<EntryData>,
        val growth: List<GrowthData>,
        val milestones: List<Triple<Long, String, Long>> // childId, key, doneAtMs
    )

    // ---------- JSON encode ----------

    private fun esc(s: String): String = buildString {
        for (c in s) when (c) {
            '"' -> append("\\\"")
            '\\' -> append("\\\\")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            else -> if (c.code < 0x20) append("\\u%04x".format(c.code)) else append(c)
        }
    }

    private fun numOrNull(v: Double?): String =
        v?.takeIf { it.isFinite() }?.toString() ?: "null"

    fun toJson(b: Bundle, exportedAtMs: Long): String = buildString {
        append("{\"app\":\"nesthaven\",\"format\":1,\"exportedAtMs\":").append(exportedAtMs)
        append(",\"children\":[")
        b.children.forEachIndexed { i, c ->
            if (i > 0) append(',')
            append("{\"id\":").append(c.id)
            append(",\"name\":\"").append(esc(c.name)).append('"')
            append(",\"birthEpochDay\":").append(c.birthEpochDay)
            append(",\"colorIndex\":").append(c.colorIndex)
            append(",\"createdAtMs\":").append(c.createdAtMs).append('}')
        }
        append("],\"entries\":[")
        b.entries.forEachIndexed { i, e ->
            if (i > 0) append(',')
            append("{\"id\":").append(e.id)
            append(",\"childId\":").append(e.childId)
            append(",\"type\":\"").append(e.type.name).append('"')
            append(",\"startMs\":").append(e.startMs)
            append(",\"endMs\":").append(e.endMs?.toString() ?: "null")
            append(",\"amountMl\":").append(numOrNull(e.amountMl))
            append(",\"side\":").append(e.side?.let { "\"${esc(it)}\"" } ?: "null")
            append(",\"subtype\":").append(e.subtype?.let { "\"${esc(it)}\"" } ?: "null")
            append(",\"note\":\"").append(esc(e.note)).append('"')
            append(",\"tempC\":").append(numOrNull(e.tempC))
            append(",\"leftMs\":").append(e.leftMs)
            append(",\"rightMs\":").append(e.rightMs)
            append(",\"source\":\"").append(esc(e.source)).append("\"}")
        }
        append("],\"growth\":[")
        b.growth.forEachIndexed { i, g ->
            if (i > 0) append(',')
            append("{\"id\":").append(g.id)
            append(",\"childId\":").append(g.childId)
            append(",\"atMs\":").append(g.atMs)
            append(",\"weightKg\":").append(numOrNull(g.weightKg))
            append(",\"heightCm\":").append(numOrNull(g.heightCm))
            append(",\"headCm\":").append(numOrNull(g.headCm)).append('}')
        }
        append("],\"milestones\":[")
        b.milestones.forEachIndexed { i, m ->
            if (i > 0) append(',')
            append("{\"childId\":").append(m.first)
            append(",\"key\":\"").append(esc(m.second)).append('"')
            append(",\"doneAtMs\":").append(m.third).append('}')
        }
        append("]}")
    }

    // ---------- JSON decode (small recursive-descent parser) ----------

    private class Parser(private val s: String) {
        var pos = 0
        private var depth = 0
        fun parse(): Any? {
            val v = value()
            ws()
            if (pos != s.length) throw IllegalArgumentException("Trailing content after JSON")
            return v
        }
        private fun ws() { while (pos < s.length && s[pos].isWhitespace()) pos++ }
        private fun value(): Any? {
            ws()
            if (pos >= s.length) throw IllegalArgumentException("Unexpected end of JSON")
            return when (s[pos]) {
                '{', '[' -> {
                    // Bound recursion so a crafted file cannot stack-overflow import.
                    if (++depth > 64) throw IllegalArgumentException("JSON nested too deeply")
                    try {
                        if (s[pos] == '{') obj() else arr()
                    } finally {
                        depth--
                    }
                }
                '"' -> str()
                't' -> { expect("true"); true }
                'f' -> { expect("false"); false }
                'n' -> { expect("null"); null }
                else -> num()
            }
        }
        private fun expect(lit: String) {
            if (!s.startsWith(lit, pos)) throw IllegalArgumentException("Bad JSON at $pos")
            pos += lit.length
        }
        private fun obj(): Map<String, Any?> {
            val map = LinkedHashMap<String, Any?>()
            pos++ // {
            ws()
            if (pos < s.length && s[pos] == '}') { pos++; return map }
            while (true) {
                ws()
                val key = str()
                ws()
                if (pos >= s.length || s[pos] != ':') throw IllegalArgumentException("Expected : at $pos")
                pos++
                map[key] = value()
                ws()
                if (pos < s.length && s[pos] == ',') { pos++; continue }
                if (pos < s.length && s[pos] == '}') { pos++; return map }
                throw IllegalArgumentException("Expected , or } at $pos")
            }
        }
        private fun arr(): List<Any?> {
            val list = mutableListOf<Any?>()
            pos++ // [
            ws()
            if (pos < s.length && s[pos] == ']') { pos++; return list }
            while (true) {
                list.add(value())
                ws()
                if (pos < s.length && s[pos] == ',') { pos++; continue }
                if (pos < s.length && s[pos] == ']') { pos++; return list }
                throw IllegalArgumentException("Expected , or ] at $pos")
            }
        }
        private fun str(): String {
            if (pos >= s.length || s[pos] != '"') {
                throw IllegalArgumentException("Expected string at $pos")
            }
            pos++
            val sb = StringBuilder()
            while (pos < s.length) {
                val c = s[pos++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= s.length) break
                        when (val e = s[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'u' -> {
                                if (pos + 4 > s.length) {
                                    throw IllegalArgumentException("Bad unicode escape")
                                }
                                val hex = s.substring(pos, pos + 4)
                                val code = hex.toIntOrNull(16)
                                    ?: throw IllegalArgumentException("Bad unicode escape")
                                sb.append(code.toChar())
                                pos += 4
                            }
                            else -> sb.append(e)
                        }
                    }
                    else -> sb.append(c)
                }
            }
            throw IllegalArgumentException("Unterminated string")
        }
        private fun num(): Double {
            val start = pos
            while (pos < s.length && (s[pos].isDigit() || s[pos] in "-+.eE")) pos++
            if (start == pos) throw IllegalArgumentException("Bad JSON value at $pos")
            val number = s.substring(start, pos).toDoubleOrNull()
                ?: throw IllegalArgumentException("Bad JSON number at $start")
            if (!number.isFinite()) throw IllegalArgumentException("Non-finite JSON number")
            return number
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun asObj(v: Any?): Map<String, Any?> = v as? Map<String, Any?> ?: emptyMap()
    private fun asList(v: Any?): List<Any?> = v as? List<Any?> ?: emptyList()
    private fun Map<String, Any?>.long(key: String, default: Long = 0): Long =
        (this[key] as? Number)?.toLong() ?: default
    private fun Map<String, Any?>.longOrNull(key: String): Long? =
        (this[key] as? Number)?.toLong()
    private fun Map<String, Any?>.doubleOrNull(key: String): Double? =
        (this[key] as? Number)?.toDouble()
    private fun Map<String, Any?>.str(key: String, default: String = ""): String =
        this[key] as? String ?: default
    private fun Map<String, Any?>.strOrNull(key: String): String? = this[key] as? String

    private fun saneAmount(v: Double?): Double? =
        v?.takeIf { it.isFinite() && it in 0.0..2000.0 }
    private fun saneTemp(v: Double?): Double? =
        v?.takeIf { it.isFinite() && it in 25.0..45.0 }
    private fun saneGrowth(v: Double?, max: Double): Double? =
        v?.takeIf { it.isFinite() && it > 0 && it <= max }
    private fun saneSide(v: String?): String? = v?.takeIf { it == "L" || it == "R" }
    private fun saneSubtype(type: EntryType, v: String?): String? = when (type) {
        EntryType.DIAPER -> v?.takeIf { it in setOf("wet", "dirty", "mixed") }
        EntryType.BOTTLE -> v?.takeIf { it in setOf("breastmilk", "formula") }
        else -> null
    }

    fun fromJson(text: String): Bundle {
        val root = asObj(Parser(text).parse())
        if (root.isEmpty() || (root["children"] !is List<*> && root["entries"] !is List<*>)) {
            throw IllegalArgumentException("Not a Nesthaven backup file")
        }
        val app = root["app"] as? String
        if (app != null && app != "nesthaven") {
            throw IllegalArgumentException("Not a Nesthaven backup file")
        }
        val children = asList(root["children"]).map { raw ->
            val o = asObj(raw)
            ChildData(
                id = o.long("id"),
                name = o.str("name", "Baby").trim().take(60).ifBlank { "Baby" },
                // Clamp to a plausible range so age math cannot explode.
                birthEpochDay = o.long("birthEpochDay").coerceIn(-25567L, 47482L),
                colorIndex = ((o.long("colorIndex") % 6) + 6).toInt() % 6,
                createdAtMs = o.long("createdAtMs").coerceAtLeast(0)
            )
        }
        val entries = asList(root["entries"]).map { raw ->
            val o = asObj(raw)
            val type = EntryType.fromName(o.str("type", "NOTE"))
            val start = o.long("startMs").coerceAtLeast(0)
            EntryData(
                id = o.long("id"),
                childId = o.long("childId"),
                type = type,
                startMs = start,
                endMs = o.longOrNull("endMs")?.coerceAtLeast(start),
                amountMl = saneAmount(o.doubleOrNull("amountMl")),
                side = saneSide(o.strOrNull("side")),
                subtype = saneSubtype(type, o.strOrNull("subtype")),
                note = o.str("note").take(2000),
                tempC = saneTemp(o.doubleOrNull("tempC")),
                leftMs = o.long("leftMs").coerceIn(0, 24 * 3600_000L),
                rightMs = o.long("rightMs").coerceIn(0, 24 * 3600_000L),
                source = o.str("source", "import")
                    .takeIf { it in setOf("phone", "watch", "widget", "import", "sample") }
                    ?: "import"
            )
        }
        val growth = asList(root["growth"]).map { raw ->
            val o = asObj(raw)
            GrowthData(
                id = o.long("id"),
                childId = o.long("childId"),
                atMs = o.long("atMs").coerceAtLeast(0),
                weightKg = saneGrowth(o.doubleOrNull("weightKg"), 100.0),
                heightCm = saneGrowth(o.doubleOrNull("heightCm"), 250.0),
                headCm = saneGrowth(o.doubleOrNull("headCm"), 100.0)
            )
        }
        val milestones = asList(root["milestones"]).map { raw ->
            val o = asObj(raw)
            Triple(o.long("childId"), o.str("key").take(64), o.long("doneAtMs").coerceAtLeast(0))
        }
        return Bundle(children, entries, growth, milestones)
    }

    // ---------- CSV ----------

    private fun csvCell(s: String): String {
        // Neutralize spreadsheet formula injection from free-text notes/names.
        val safe = if (s.firstOrNull() in setOf('=', '+', '-', '@', '\t', '\r')) "'$s" else s
        return if (safe.any { it == ',' || it == '"' || it == '\n' }) {
            "\"" + safe.replace("\"", "\"\"") + "\""
        } else safe
    }

    fun entriesToCsv(entries: List<EntryData>, childNames: Map<Long, String>): String = buildString {
        append("child,type,start_iso,end_iso,start_ms,end_ms,amount_ml,side,subtype,temp_c,left_ms,right_ms,note,source\n")
        for (e in entries.sortedBy { it.startMs }) {
            val cells = listOf(
                childNames[e.childId] ?: e.childId.toString(),
                e.type.name,
                java.time.Instant.ofEpochMilli(e.startMs).toString(),
                e.endMs?.let { java.time.Instant.ofEpochMilli(it).toString() } ?: "",
                e.startMs.toString(),
                e.endMs?.toString() ?: "",
                e.amountMl?.toString() ?: "",
                e.side ?: "",
                e.subtype ?: "",
                e.tempC?.toString() ?: "",
                e.leftMs.toString(),
                e.rightMs.toString(),
                e.note,
                e.source
            )
            append(cells.joinToString(",") { csvCell(it) }).append('\n')
        }
    }

    /** Parse our own CSV export back. Child names map to existing/new children by caller. */
    fun entriesFromCsv(text: String): List<Pair<String, EntryData>> {
        val rows = parseCsv(text)
        if (rows.isEmpty()) return emptyList()
        val header = rows.first().map { it.trim().lowercase() }
        fun idx(name: String) = header.indexOf(name)
        val iChild = idx("child"); val iType = idx("type")
        val iStart = idx("start_ms"); val iEnd = idx("end_ms")
        val iAmt = idx("amount_ml"); val iSide = idx("side"); val iSub = idx("subtype")
        val iTemp = idx("temp_c"); val iLeft = idx("left_ms"); val iRight = idx("right_ms")
        val iNote = idx("note"); val iSource = idx("source")
        if (iType < 0 || iStart < 0) throw IllegalArgumentException("Not a Nesthaven CSV export")
        val out = mutableListOf<Pair<String, EntryData>>()
        for (row in rows.drop(1)) {
            if (row.all { it.isBlank() }) continue
            fun cell(i: Int): String = if (i in row.indices) row[i].trim() else ""
            val start = (cell(iStart).toLongOrNull() ?: continue).coerceAtLeast(0)
            val type = EntryType.fromName(cell(iType))
            fun unformula(v: String): String =
                if (v.length > 1 && v[0] == '\'' && v[1] in setOf('=', '+', '-', '@')) {
                    v.drop(1)
                } else v
            out.add(
                unformula(cell(iChild)).take(60) to EntryData(
                    childId = 0,
                    type = type,
                    startMs = start,
                    endMs = cell(iEnd).toLongOrNull()?.coerceAtLeast(start),
                    amountMl = saneAmount(cell(iAmt).toDoubleOrNull()),
                    side = saneSide(cell(iSide).ifBlank { null }),
                    subtype = saneSubtype(type, cell(iSub).ifBlank { null }),
                    note = unformula(cell(iNote)).take(2000),
                    tempC = saneTemp(cell(iTemp).toDoubleOrNull()),
                    leftMs = (cell(iLeft).toLongOrNull() ?: 0).coerceIn(0, 24 * 3600_000L),
                    rightMs = (cell(iRight).toLongOrNull() ?: 0).coerceIn(0, 24 * 3600_000L),
                    source = "import"
                )
            )
        }
        return out
    }

    fun parseCsv(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                inQuotes && c == '"' && i + 1 < text.length && text[i + 1] == '"' -> {
                    cell.append('"'); i++
                }
                c == '"' -> inQuotes = !inQuotes
                !inQuotes && c == ',' -> { row.add(cell.toString()); cell.clear() }
                !inQuotes && (c == '\n' || c == '\r') -> {
                    if (c == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++
                    row.add(cell.toString()); cell.clear()
                    rows.add(row); row = mutableListOf()
                }
                else -> cell.append(c)
            }
            i++
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) {
            row.add(cell.toString())
            rows.add(row)
        }
        return rows
    }
}
