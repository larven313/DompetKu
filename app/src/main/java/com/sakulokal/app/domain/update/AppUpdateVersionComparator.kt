package com.sakulokal.app.domain.update

object AppUpdateVersionComparator {
    private val repoRegex = Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$")

    fun isValidOwnerRepo(ownerRepo: String): Boolean =
        repoRegex.matches(ownerRepo.trim())

    /**
     * Membandingkan dua versi semantik seperti "v1.0.10" dan "1.0.2".
     * Mengembalikan nilai > 0 jika [remoteVersion] lebih baru dari [currentVersion].
     */
    fun compareVersions(remoteVersion: String, currentVersion: String): Int {
        val remoteParts = normalizeSegments(remoteVersion)
        val currentParts = normalizeSegments(currentVersion)
        val maxLen = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r != c) return r.compareTo(c)
        }
        return 0
    }

    fun isNewerVersion(remoteVersion: String, currentVersion: String): Boolean =
        compareVersions(remoteVersion, currentVersion) > 0

    private fun normalizeSegments(raw: String): List<Int> {
        val stripped = raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore("-")
            .substringBefore("+")
        return stripped.split(".")
            .map { part -> part.filter { it.isDigit() }.toIntOrNull() ?: 0 }
    }
}
