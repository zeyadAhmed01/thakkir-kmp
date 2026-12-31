package com.thakkir.poc

import android.content.Context
import android.util.Xml
import com.thakkir.shared.*
import java.security.MessageDigest
import org.xmlpull.v1.XmlPullParser

internal fun verifiedAsset(context: Context, file: String, sha: String): ByteArray {
    // Android packages .gz assets under the original name and inflates them at build time.
    val bytes = context.assets.open(file).use { it.readBytes() }
    val actual = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") {
        (it.toInt() and 255).toString(16).padStart(2, '0')
    }
    check(actual == sha)
    return bytes
}

internal fun loadQuran(context: Context): Library.Loaded {
    val xml = verifiedAsset(context, "quran-data.xml", "8867c1d88191472adec9db694b3cd9f135b1a2ef580574d32cf888dcb22c5c7a")
    val text = verifiedAsset(context, "quran.txt", "bf4f57b968d03f4131c070b1e285da9be0e0a108a21c910e872801ca273312c8")
    val chapters = mutableListOf<Pair<String, String>>()
    val pages = mutableMapOf<String, Int>()
    val parser = Xml.newPullParser()
    parser.setInput(xml.inputStream(), "UTF-8")
    fun attr(key: String) = checkNotNull(parser.getAttributeValue(null, key))
    while (parser.next() != XmlPullParser.END_DOCUMENT) {
        if (parser.eventType != XmlPullParser.START_TAG) continue
        when (parser.name) {
            "sura" -> {
                check(attr("index").toInt() == chapters.size + 1)
                check(attr("ayas").toInt() == chapterSizes[chapters.size])
                chapters += attr("name") to attr("tname")
            }
            "page" -> pages[attr("sura") + "|" + attr("aya")] = attr("index").toInt()
        }
    }
    check(chapters.size == 114 && pages.size == 604)
    val lines = text.decodeToString(throwOnInvalidSequence = true).lineSequence()
        .filter { it.isNotBlank() && !it.startsWith('#') }.iterator()
    var page = 0
    val result = chapters.mapIndexed { s, names ->
        Surah(names.first, names.second, List(chapterSizes[s]) { a ->
            val ref = "${s+1}|${a+1}"
            pages[ref]?.let { check(it == page + 1); page = it }
            val line = lines.next()
            check(line.startsWith("$ref|") && page > 0)
            Verse(line.substring(ref.length + 1).also { check(it.isNotBlank()) }, page)
        })
    }
    check(!lines.hasNext() && page == 604 && result.sumOf { it.verses.size } == 6236)
    return Library.Loaded(result)
}
