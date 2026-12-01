// In-app meta-search across a fixed set of recipe sites (static HTML, Jsoup).
package com.dinnerrecipes.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

data class SearchHit(
    val site: String,
    val title: String,
    val url: String,
    val imageUrl: String?,
)

object SearchApi {

    private enum class Kind { WORDPRESS, BBC, BONAPPETIT }
    private data class Site(val name: String, val searchUrl: String, val kind: Kind)

    private val sites = listOf(
        Site("RecipeTin Eats", "https://www.recipetineats.com/?s=", Kind.WORDPRESS),
        Site("BBC Good Food", "https://www.bbcgoodfood.com/search?q=", Kind.BBC),
        Site("Bon Appétit", "https://www.bonappetit.com/search?content=recipe&q=", Kind.BONAPPETIT),
        Site("Budget Bytes", "https://www.budgetbytes.com/?s=", Kind.WORDPRESS),
        Site("Minimalist Baker", "https://minimalistbaker.com/?s=", Kind.WORDPRESS),
        Site("Cookie and Kate", "https://cookieandkate.com/?s=", Kind.WORDPRESS),
    )

    suspend fun search(query: String): List<SearchHit> = withContext(Dispatchers.IO) {
        val q = java.net.URLEncoder.encode(query.trim(), "UTF-8")
        sites.flatMap { site ->
            runCatching { parseSite(site, site.searchUrl + q) }.getOrDefault(emptyList())
        }
    }

    // General web search via DuckDuckGo (static HTML, no key). Google blocks
    // in-app scraping, so this is the reliable general-search option.
    suspend fun searchWeb(query: String): List<SearchHit> = withContext(Dispatchers.IO) {
        runCatching {
            val q = java.net.URLEncoder.encode(query.trim(), "UTF-8")
            val doc: Document = Jsoup.connect("https://html.duckduckgo.com/html/?q=$q")
                .userAgent(
                    "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 " +
                        "(KHTML, like Gecko) Chrome/120 Mobile Safari/537.36"
                )
                .timeout(15000)
                .get()
            doc.select("a.result__a").mapNotNull { a ->
                val title = a.text().trim()
                val raw = a.absUrl("href")
                val real = if (raw.contains("uddg=")) {
                    java.net.URLDecoder.decode(
                        raw.substringAfter("uddg=").substringBefore("&"),
                        "UTF-8",
                    )
                } else raw
                if (title.length < 3 || !real.startsWith("http")) return@mapNotNull null
                SearchHit(site = "Web", title = title, url = real, imageUrl = null)
            }.take(10)
        }.getOrDefault(emptyList())
    }

    private fun parseSite(site: Site, url: String): List<SearchHit> {
        val doc: Document = Jsoup.connect(url)
            .userAgent(
                "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 " +
                    "(KHTML, like Gecko) Chrome/120 Mobile Safari/537.36"
            )
            .timeout(15000)
            .get()

        val anchors = when (site.kind) {
            Kind.WORDPRESS -> doc.select("main h2 a, main h3 a, article h2 a, article h3 a")
            // BBC / Bon Appétit put the title in an <h2>; nav links don't, so
            // require :has(h2) to avoid grabbing menu/collection links.
            Kind.BBC -> doc.select("a[href*='/recipes/']:has(h2)")
            Kind.BONAPPETIT -> doc.select("a[href*='/recipe/']:has(h2)")
        }

        // Some sites (BBC, Bon Appétit) wrap the image and the title in separate
        // links that share the same href. Map href -> image up front.
        val imageByHref: Map<String, String> = doc.select("a[href] img").mapNotNull { el ->
            val href = el.parent()?.absUrl("href") ?: return@mapNotNull null
            val src = el.absUrl("src")
                .ifBlank { el.attr("data-src") }
                .ifBlank { el.attr("data-lazy-src") }
                .ifBlank { el.attr("srcset").substringBefore(",").trim().substringBefore(" ") }
            if (src.startsWith("http")) href to src else null
        }.toMap()

        return anchors
            .mapNotNull { a ->
                val title = a.text().trim()
                val href = a.absUrl("href")
                if (title.length < 3 || !href.startsWith("http")) return@mapNotNull null

                val ownImg = a.select("img").firstOrNull()
                // Climb up to 6 ancestors; the thumbnail lives in the card.
                var ancestorImg: Element? = null
                var p: Element? = a.parent()
                var depth = 0
                while (p != null && depth < 6) {
                    val found = p.select("img").firstOrNull()
                    if (found != null) { ancestorImg = found; break }
                    p = p.parent()
                    depth++
                }
                val image = ownImg?.let { el ->
                    el.absUrl("src")
                        .ifBlank { el.attr("data-src") }
                        .ifBlank { el.attr("data-lazy-src") }
                        .ifBlank { el.attr("data-original") }
                        .ifBlank {
                            el.attr("srcset").substringBefore(",").trim().substringBefore(" ")
                        }
                } ?: imageByHref[href] ?: ancestorImg?.let { el ->
                    el.absUrl("src")
                        .ifBlank { el.attr("data-src") }
                        .ifBlank { el.attr("data-lazy-src") }
                        .ifBlank { el.attr("srcset").substringBefore(",").trim().substringBefore(" ") }
                }
                SearchHit(
                    site = site.name,
                    title = title,
                    url = href,
                    imageUrl = image?.takeIf { it.startsWith("http") },
                )
            }
            .distinctBy { it.url }
            .take(8)
    }
}