package app.linksheet.feature.downloader.core

/**
 * Decodes the delimited string used to store the set of chosen downloader packages.
 */
fun decodePackageSet(value: String?): Set<String> {
    return value
        ?.split(',', '\n')
        ?.map { it.trim() }
        ?.filter { it.isNotEmpty() }
        ?.toSet()
        ?: emptySet()
}

/**
 * Encodes a set of packages for storage in a plain string preference.
 */
fun encodePackageSet(packages: Collection<String>): String {
    return packages
        .asSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .toSortedSet()
        .joinToString(",")
}
