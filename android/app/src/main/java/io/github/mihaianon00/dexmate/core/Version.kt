package io.github.mihaianon00.dexmate.core

/** Android versionCode for a "major.minor.patch" version: major*10000 + minor*100 + patch. */
fun versionCodeOf(version: String): Int {
    val (major, minor, patch) = version.split(".").map(String::toInt)
    return major * 10000 + minor * 100 + patch
}
