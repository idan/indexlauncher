package app.indexlauncher.model

import java.text.Collator
import java.text.Normalizer
import java.util.Base64

/** A launchable activity or a shortcut pinned by this launcher. */
data class AppEntry(
    val packageName: String,
    val activityName: String,
    val label: String,
    val profileSerial: Long? = null,
    val indexLabel: String = label,
    val englishLabel: String? = null,
    val shortcutId: String? = null,
) {
    // Shortcut IDs are arbitrary strings; encode them to keep newline-separated favorites safe.
    // Activity/label changes must not change a pinned shortcut's identity.
    val id: String get() = if (shortcutId != null) {
        val encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(shortcutId.toByteArray(Charsets.UTF_8))
        "shortcut:${profileSerial ?: "personal"}:$packageName:$encoded"
    } else if (profileSerial == null) "$packageName/$activityName"
        else "profile:$profileSerial:$packageName/$activityName"
}

/** Local shortcut names drive display, search, and sorting, without changing launch identity. */
fun AppEntry.withShortcutName(name: String?, romanize: (String) -> String): AppEntry {
    if (shortcutId == null) return this
    val displayName = name?.trim()?.takeIf(String::isNotBlank) ?: label
    return copy(label = displayName, indexLabel = romanize(displayName))
}

data class AppSection(val letter: Char, val apps: List<AppEntry>)

/** Sort by the same Latin key used for sections, without changing the displayed label. */
fun sortAppsForIndex(apps: List<AppEntry>, collator: Collator): List<AppEntry> =
    apps.sortedWith(compareBy<AppEntry, String>(collator) { it.indexLabel }.thenBy { it.id })

/** Keep the repository's alphabetical ordering while narrowing the list. */
fun searchApps(apps: List<AppEntry>, query: String): List<AppEntry> {
    val term = query.trim()
    return if (term.isEmpty()) apps else apps.filter {
        it.label.contains(term, ignoreCase = true) ||
            it.indexLabel.contains(term, ignoreCase = true) ||
            it.englishLabel?.contains(term, ignoreCase = true) == true
    }
}

/** Numeric and untransliterated initials live under #; Latin names use A–Z. */
fun sectionFor(label: String): Char {
    val first = Normalizer.normalize(label.trimStart(), Normalizer.Form.NFD)
        .firstOrNull()?.uppercaseChar()
    return first?.takeIf { it in 'A'..'Z' } ?: '#'
}

fun preferredIndexLabel(romanizedLabel: String, englishLabel: String?): String =
    if (sectionFor(romanizedLabel) == '#' && englishLabel != null && sectionFor(englishLabel) != '#') {
        englishLabel
    } else romanizedLabel

fun groupAppsByLetter(apps: List<AppEntry>): List<AppSection> {
    val grouped = apps.groupBy { sectionFor(it.indexLabel) }
    return (listOf('#') + ('A'..'Z')).mapNotNull { letter ->
        grouped[letter]?.let { AppSection(letter, it) }
    }
}
