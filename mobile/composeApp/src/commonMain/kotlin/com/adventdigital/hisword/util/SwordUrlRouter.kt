package com.adventdigital.hisword.util

/**
 * Universal Ezra-style `sword://Module/Key` and `sword:///Key` URI router (`EZ.12`).
 */
sealed class SwordUrlTarget {
    data class Strongs(val key: String, val moduleKey: String? = null) : SwordUrlTarget()
    data class Dictionary(val moduleKey: String, val entryKey: String) : SwordUrlTarget()
    data class Scripture(val reference: String, val moduleKey: String? = null) : SwordUrlTarget()
}

object SwordUrlRouter {
    private val STRONGS_REGEX = Regex("^[HG]0?\\d{1,5}$", RegexOption.IGNORE_CASE)
    private val SCRIPTURE_REGEX = Regex("^[1-3]?[A-Za-z]+[.\\s]+\\d+[:.]\\d+.*$")

    fun parse(uri: String): SwordUrlTarget? {
        val trimmed = uri.trim()
        // Bishop internal SWORD HTML link: passagestudy.jsp?key=John+3%3A16&mod=KJV
        if (trimmed.contains("passagestudy.jsp", ignoreCase = true)) {
            val qIdx = trimmed.indexOf('?')
            if (qIdx >= 0) {
                val params = trimmed.substring(qIdx + 1).split('&').mapNotNull { pair ->
                    val eq = pair.indexOf('=')
                    if (eq > 0) pair.substring(0, eq).lowercase() to pair.substring(eq + 1) else null
                }.toMap()
                val key = params["key"]?.replace('+', ' ')?.replace("%3A", ":", ignoreCase = true)?.replace("%20", " ")?.trim()
                val mod = params["mod"]?.trim()?.ifBlank { null }
                if (!key.isNullOrBlank()) return SwordUrlTarget.Scripture(key, mod)
            }
        }
        if (!trimmed.startsWith("sword://", ignoreCase = true)) return null
        val rest = trimmed.substring("sword://".length)
        val slash = rest.indexOf('/')
        val moduleKey = if (slash > 0) rest.substring(0, slash).trim().ifBlank { null } else null
        val targetKey = (if (slash >= 0) rest.substring(slash + 1) else rest).trim()
        if (targetKey.isEmpty()) return null

        if (STRONGS_REGEX.matches(targetKey) || (moduleKey != null && moduleKey.contains("strongs", ignoreCase = true))) {
            val normalized = targetKey.uppercase().let { k ->
                if (k.length > 2 && (k.startsWith("H") || k.startsWith("G"))) {
                    k[0] + (k.substring(1).trimStart('0').ifEmpty { "0" })
                } else k
            }
            return SwordUrlTarget.Strongs(normalized, moduleKey)
        }

        if (moduleKey == null || SCRIPTURE_REGEX.matches(targetKey)) {
            return SwordUrlTarget.Scripture(targetKey, moduleKey)
        }

        return SwordUrlTarget.Dictionary(moduleKey, targetKey)
    }
}
