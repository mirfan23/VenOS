package com.vendsar.venos.entertainment

import java.net.URI
import java.util.Locale

private val packageNamePattern = Regex("[A-Za-z][A-Za-z0-9_]*(?:\\.[A-Za-z][A-Za-z0-9_]*)+")
private val imageTags = Regex("""(?is)<!--.*?-->|<script\b[^>]*>.*?</script\s*>|<(meta|img)\b[^<>]*>""")
private val attribute = Regex("""([\w:-]+)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s"'=<>]+))""")
private val numericHost = Regex("[0-9.]+")
private val googleImageSize = Regex("""=w(\d+)-h(\d+)(?:[-?]|$)""")

internal fun playListing(packageName: String): URI? = packageName
    .takeIf { it.matches(packageNamePattern) }
    ?.let { URI("https://play.google.com/store/apps/details?id=$it&hl=en") }

internal fun normalizeGameBannerInput(text: String): String = text.filterNot(Char::isWhitespace)

internal fun httpsBannerLink(text: String): URI? {
    val link = runCatching { URI(text.trim()) }.getOrNull() ?: return null
    val host = link.host?.lowercase(Locale.ROOT) ?: return null
    return link.takeIf {
        it.scheme.equals("https", ignoreCase = true) && it.userInfo == null &&
            (it.port == -1 || it.port == 443) && '.' in host && host != "localhost" &&
            !host.endsWith(".localhost") && !host.endsWith(".local") && !host.matches(numericHost)
    }
}

internal fun URI.isPlayBannerImage(): Boolean = host?.lowercase(Locale.ROOT)
    ?.endsWith(".googleusercontent.com") == true

internal fun URI.playBannerPreview(): URI? {
    if (!isPlayBannerImage() || rawQuery != null) return null
    val size = googleImageSize.find(rawPath) ?: return null
    return URI("https://$host${rawPath.substring(0, size.range.first)}=w160-h160")
}

internal fun URI.isPlayListing(): Boolean =
    host.equals("play.google.com", ignoreCase = true) &&
        (path == "/store/apps/details" || path?.startsWith("/store/apps/details/") == true)

internal fun URI.canonicalPlayListing(): URI? =
    query?.split('&')?.firstOrNull { it.startsWith("id=") }?.substringAfter('=')?.let(::playListing)

internal fun bannerImageLinks(html: String, page: URI, play: Boolean): List<URI> {
    val metadata = linkedMapOf<String, URI>()
    val screenshots = linkedSetOf<URI>()
    fun resolve(value: String): URI? {
        val decoded = value.replace("&amp;", "&").replace("&#38;", "&").replace("&#x26;", "&")
        if (decoded.isBlank()) return null
        val absolute = runCatching { page.resolve(decoded.trim()) }.getOrNull() ?: return null
        return httpsBannerLink(absolute.toString())?.takeIf { !play || it.isPlayBannerImage() }
    }
    for (tag in imageTags.findAll(html)) {
        val type = tag.groups[1]?.value?.lowercase(Locale.ROOT) ?: continue
        val attributes = attribute.findAll(tag.value).associate {
            it.groupValues[1].lowercase(Locale.ROOT) to it.groupValues.drop(2).firstOrNull(String::isNotBlank).orEmpty()
        }
        if (type == "meta") {
            val name = (attributes["property"] ?: attributes["name"])?.lowercase(Locale.ROOT)
            if (name == "og:image" || name == "og:image:secure_url" || name == "twitter:image") {
                attributes["content"]?.let(::resolve)?.let { metadata.putIfAbsent(name, it) }
            }
        } else if (play && attributes["alt"]?.startsWith("Screenshot", ignoreCase = true) == true) {
            val choices = attributes["srcset"].orEmpty().split(',').map { it.trim().substringBefore(' ') }
            val image = (choices.asReversed() + listOfNotNull(attributes["src"], attributes["data-src"]))
                .firstNotNullOfOrNull(::resolve) ?: continue
            val size = googleImageSize.find(image.rawPath)?.groupValues
            val width = size?.get(1)?.toIntOrNull()
            val height = size?.get(2)?.toIntOrNull()
            if (width == null || height == null || width >= height * 1.25) screenshots.add(image)
            if (screenshots.size >= 12) break
        }
    }
    return (screenshots + listOfNotNull(
        metadata["og:image:secure_url"], metadata["og:image"], metadata["twitter:image"],
    )).toList()
}
