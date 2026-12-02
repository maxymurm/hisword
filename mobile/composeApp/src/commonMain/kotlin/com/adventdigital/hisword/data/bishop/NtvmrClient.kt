package com.adventdigital.hisword.data.bishop

import io.ktor.client.HttpClient
import io.ktor.client.request.forms.submitForm
import io.ktor.client.statement.bodyAsText
import io.ktor.http.Parameters
import kotlinx.serialization.Serializable

/**
 * CrossWire Bishop INTF / NTVMR Manuscript Witness & Variant Study KMP Client (`BS.2`).
 */
@Serializable
data class NtvmrPage(
    val pageId: String,
    val folio: String,
    val biblicalContent: String,
    val thumbUrl: String? = null,
    val viewUrl: String? = null,
    val transcriptionUrl: String? = null,
)

@Serializable
data class NtvmrManuscript(
    val docId: String,
    val gaNum: String,
    val gaFull: String,
    val century: String,
    val pages: List<NtvmrPage> = emptyList(),
)

class NtvmrClient(private val httpClient: HttpClient) {
    companion object {
        const val BASE_URL = "https://ntvmr.uni-muenster.de/community/vmr/api"

        fun isNewTestament(bookId: Int): Boolean = bookId in 40..66

        fun digitalEcmUrl(osisRef: String): String =
            "$BASE_URL/variant/apparatus/get/?segmentGroupID=-5&collapseByz=false&collapseA=false" +
                "&format=html&witnessDelimiter=.%20&includeBaseline=1010100&cleanHands=true" +
                "&indexContent=$osisRef"

        /**
         * Pure-Kotlin XML parser for INTF NTVMR `<manuscript>` responses (works offline & unit-tested).
         */
        fun parseWitnessXml(xml: String): List<NtvmrManuscript> {
            val results = mutableListOf<NtvmrManuscript>()
            val msRegex = Regex("<manuscript\\b([^>]*)>(.*?)</manuscript>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
            val pageRegex = Regex("<page\\b([^>]*)>(.*?)</page>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))

            fun attr(attrs: String, name: String): String =
                Regex("\\b$name=\"([^\"]*)\"", RegexOption.IGNORE_CASE).find(attrs)?.groupValues?.get(1)?.trim().orEmpty()

            for (msMatch in msRegex.findAll(xml)) {
                val msAttrs = msMatch.groupValues[1]
                val msBody = msMatch.groupValues[2]
                val docId = attr(msAttrs, "docID")
                val gaFull = attr(msAttrs, "gaNum")
                val gaNum = gaFull.replace(Regex("\\([^)]*\\)"), "").trim().ifBlank { gaFull }
                val century = Regex("<originYear>(.*?)</originYear>", RegexOption.IGNORE_CASE)
                    .find(msBody)?.groupValues?.get(1)?.trim().orEmpty()

                val pages = pageRegex.findAll(msBody).map { pgMatch ->
                    val pgAttrs = pgMatch.groupValues[1]
                    val pgBody = pgMatch.groupValues[2]
                    val imgTag = Regex("<image\\b([^>]*)/?>", RegexOption.IGNORE_CASE).find(pgBody)?.groupValues?.get(1).orEmpty()
                    val transTag = Regex("<transcription\\b([^>]*)/?>", RegexOption.IGNORE_CASE).find(pgBody)?.groupValues?.get(1).orEmpty()
                    NtvmrPage(
                        pageId = attr(pgAttrs, "pageID"),
                        folio = attr(pgAttrs, "folio"),
                        biblicalContent = attr(pgAttrs, "biblicalContent"),
                        thumbUrl = attr(imgTag, "thumbURL").ifBlank { null },
                        viewUrl = attr(imgTag, "viewURL").ifBlank { null },
                        transcriptionUrl = attr(transTag, "uri").ifBlank { null },
                    )
                }.toList()

                results.add(NtvmrManuscript(docId, gaNum, gaFull, century, pages))
            }
            return results
        }
    }

    suspend fun fetchWitnesses(osisRef: String, limit: Int = 40): Result<List<NtvmrManuscript>> = runCatching {
        val xml = httpClient.submitForm(
            url = "$BASE_URL/metadata/liste/search/",
            formParameters = Parameters.build {
                append("biblicalContent", osisRef)
                append("detail", "page")
                append("limit", limit.coerceIn(1, 60).toString())
            },
        ).bodyAsText()
        parseWitnessXml(xml)
    }

    suspend fun fetchCollationHtml(osisRef: String, format: String = "graph"): Result<String> = runCatching {
        val isTable = format == "atable"
        httpClient.submitForm(
            url = "$BASE_URL/collate/",
            formParameters = Parameters.build {
                append("baseText", if (isTable) "NA28" else "ECM")
                if (isTable) append("loadModule", "ECM")
                append("indexContent", osisRef)
                append("extraVerses", "0")
                append("documentGroupID", "22")
                append("ignorePunctuation", "true")
                append("ignoreSupplied", "true")
                append("ignoreUnclear", "true")
                append("ignoreAccents", "true")
                append("lang", "grc")
                append("preferUser", "")
                append("regUserID", "intfadmin")
                append("format", if (isTable) "atable" else "graph")
            },
        ).bodyAsText()
    }
}
