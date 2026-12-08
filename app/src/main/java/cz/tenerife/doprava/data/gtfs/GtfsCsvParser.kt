package cz.tenerife.doprava.data.gtfs

import java.io.BufferedReader

/**
 * Lightweight streaming RFC-4180 CSV parser for GTFS files.
 * Reads row by row over a [BufferedReader] without loading entire files into memory.
 */
object GtfsCsvParser {

    class CsvRow(
        private val headerIndex: Map<String, Int>,
        private val values: List<String>
    ) {
        fun get(columnName: String): String? {
            val index = headerIndex[columnName] ?: return null
            return values.getOrNull(index)?.trim()?.takeIf { it.isNotEmpty() }
        }
    }

    inline fun stream(
        reader: BufferedReader,
        onRow: (CsvRow) -> Unit
    ) {
        val headerFields = readNextRecord(reader) ?: return
        val headerIndex = HashMap<String, Int>(headerFields.size * 2)
        headerFields.forEachIndexed { idx, rawHeader ->
            val cleanHeader = rawHeader
                .removePrefix("\uFEFF")
                .trim()
            if (cleanHeader.isNotEmpty()) {
                headerIndex[cleanHeader] = idx
            }
        }
        if (headerIndex.isEmpty()) return

        while (true) {
            val fields = readNextRecord(reader) ?: break
            if (fields.size == 1 && fields[0].isBlank()) continue
            onRow(CsvRow(headerIndex, fields))
        }
    }

    @PublishedApi
    internal fun readNextRecord(reader: BufferedReader): List<String>? {
        var line = reader.readLine() ?: return null
        while (line.isEmpty()) {
            line = reader.readLine() ?: return null
        }

        val fields = ArrayList<String>(16)
        val currentField = StringBuilder(64)
        var inQuotes = false
        var currentLine: String? = line

        while (currentLine != null) {
            var i = 0
            val len = currentLine.length
            while (i < len) {
                val ch = currentLine[i]
                if (inQuotes) {
                    if (ch == '"') {
                        if (i + 1 < len && currentLine[i + 1] == '"') {
                            currentField.append('"')
                            i++
                        } else {
                            inQuotes = false
                        }
                    } else {
                        currentField.append(ch)
                    }
                } else {
                    when (ch) {
                        '"' -> inQuotes = true
                        ',' -> {
                            fields.add(currentField.toString())
                            currentField.setLength(0)
                        }
                        else -> currentField.append(ch)
                    }
                }
                i++
            }

            if (inQuotes) {
                currentField.append('\n')
                currentLine = reader.readLine()
            } else {
                break
            }
        }

        fields.add(currentField.toString())
        return fields
    }
}
