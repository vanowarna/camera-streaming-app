package io.github.vanowarna.afterlens.buildlogic

/**
 * The release signing key, read from environment variables (doc 12 §4).
 *
 * All four variables set: release builds are signed with that key.
 * None set: release builds are left unsigned (CI checks, F-Droid, reproducibility checks).
 * Some set: the build fails, so a half-configured release can never fall back to another key.
 * There is deliberately no fallback to the debug key.
 */
class ReleaseSigning private constructor(
    val storeFile: String,
    val storePassword: String,
    val keyAlias: String,
    val keyPassword: String
) {
    // Never print the passwords, even by accident in a build log.
    override fun toString() =
        "ReleaseSigning(storeFile=$storeFile, keyAlias=$keyAlias, passwords=***)"

    companion object {
        const val KEYSTORE = "AFTERLENS_KEYSTORE"
        const val KEYSTORE_PASSWORD = "AFTERLENS_KEYSTORE_PASSWORD"
        const val KEY_ALIAS = "AFTERLENS_KEY_ALIAS"
        const val KEY_PASSWORD = "AFTERLENS_KEY_PASSWORD"
        val VARIABLES = listOf(KEYSTORE, KEYSTORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD)

        /** Null when no variable is set; throws [IllegalStateException] when only some are. */
        fun fromEnvironment(read: (String) -> String?): ReleaseSigning? {
            val values = VARIABLES.associateWith { name -> read(name)?.takeIf { it.isNotEmpty() } }
            if (values.values.all { it == null }) return null
            val missing = values.filterValues { it == null }.keys
            check(missing.isEmpty()) {
                "Release signing needs all of ${VARIABLES.joinToString()}; " +
                    "missing: ${missing.joinToString()}. " +
                    "Set all four to sign, or none to build an unsigned release."
            }
            return ReleaseSigning(
                storeFile = values.getValue(KEYSTORE)!!,
                storePassword = values.getValue(KEYSTORE_PASSWORD)!!,
                keyAlias = values.getValue(KEY_ALIAS)!!,
                keyPassword = values.getValue(KEY_PASSWORD)!!
            )
        }
    }
}
