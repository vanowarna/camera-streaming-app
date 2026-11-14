package io.github.vanowarna.afterlens.buildlogic

/**
 * Rules for the app's `versionName` and `versionCode` (doc 10 §11, D-44).
 *
 * The values themselves are **literals** in `app/build.gradle.kts` (F-Droid's update checker
 * reads them from the file at the tag), bumped by a release commit before tagging. This class
 * only checks them, so a wrong number can never be released:
 *
 * - [checkLiteral]: the versionCode must match the versionName by the scheme below.
 * - [checkTag]: release builds pass the tag without its `v`
 *   (`-PafterlensExpectedVersion=1.0.0-rc.1`); the build fails unless versionName equals it.
 *
 * Accepted names are `MAJOR.MINOR.PATCH` and `MAJOR.MINOR.PATCH-rc.N`, plus `0.0.0-dev`
 * (code 1) for the development state between releases.
 *
 * versionCode = (MAJOR*10000 + MINOR*100 + PATCH) * 100 + S, where S is N for `-rc.N`
 * (1..98) and 99 for the final release. Every release candidate installs below its final
 * release, later candidates above earlier ones, and the next version above all of them:
 * `1.0.0-rc.1` = 1000001 < `1.0.0-rc.2` = 1000002 < `1.0.0` = 1000099 < `1.0.1-rc.1` = 1000101.
 */
class AfterlensVersion private constructor(val name: String, val code: Int) {

    override fun toString() = "$name ($code)"

    companion object {
        /** Gradle property with the version the release tag expects. */
        const val EXPECTED_PROPERTY = "afterlensExpectedVersion"
        const val DEV_NAME = "0.0.0-dev"
        const val DEV_CODE = 1

        /** Keeps versionCode below Google Play's limit of 2,100,000,000. */
        private const val MAX_MAJOR = 2099
        private const val MAX_MINOR_PATCH = 99
        private const val MAX_RC = 98
        private const val FINAL_SUFFIX = 99

        private const val PART = "(0|[1-9][0-9]{0,8})"
        private val PATTERN = Regex("""$PART\.$PART\.$PART(?:-rc\.([1-9][0-9]{0,8}))?""")

        val DEV = AfterlensVersion(DEV_NAME, DEV_CODE)

        /** Parses `MAJOR.MINOR.PATCH[-rc.N]` or `0.0.0-dev`; throws [IllegalArgumentException]. */
        fun parse(version: String): AfterlensVersion {
            if (version == DEV_NAME) return DEV
            val match = PATTERN.matchEntire(version)
            require(match != null) {
                "Invalid version '$version': expected MAJOR.MINOR.PATCH or " +
                    "MAJOR.MINOR.PATCH-rc.N without a leading 'v' (for example 1.0.0 or " +
                    "1.0.0-rc.1), or $DEV_NAME."
            }
            val (major, minor, patch) = (1..3).map { match.groupValues[it].toInt() }
            val rc = match.groupValues[4].takeIf { it.isNotEmpty() }?.toInt()
            require(major <= MAX_MAJOR) {
                "Invalid version '$version': MAJOR must be at most $MAX_MAJOR."
            }
            require(minor <= MAX_MINOR_PATCH && patch <= MAX_MINOR_PATCH) {
                "Invalid version '$version': MINOR and PATCH must be at most $MAX_MINOR_PATCH."
            }
            require(rc == null || rc <= MAX_RC) {
                "Invalid version '$version': rc.N must be at most $MAX_RC."
            }
            val code = baseCode(major, minor, patch) * 100 + (rc ?: FINAL_SUFFIX)
            return AfterlensVersion(version, code)
        }

        /** D-44's original number, MAJOR*10000 + MINOR*100 + PATCH (1.2.3 -> 10203). */
        fun baseCode(major: Int, minor: Int, patch: Int): Int = major * 10000 + minor * 100 + patch

        /** Fails unless the literal [code] is the one the scheme gives for the literal [name]. */
        fun checkLiteral(name: String, code: Int): AfterlensVersion {
            val expected = parse(name)
            require(expected.code == code) {
                "versionCode $code does not match versionName '$name' in " +
                    "app/build.gradle.kts: it must be ${expected.code} (doc 10 §11)."
            }
            return expected
        }

        /**
         * Fails unless [expected] (the release tag without `v`; null or blank = not a release
         * build) equals the literal [name]. The fix is a release commit that bumps the literals.
         */
        fun checkTag(expected: String?, name: String) {
            val tag = expected?.trim().orEmpty()
            if (tag.isEmpty()) return
            require(tag == name) {
                "The tag says version '$tag' but app/build.gradle.kts has versionName " +
                    "'$name'. Bump versionName/versionCode in a release commit first, then tag " +
                    "that commit (doc 10 §11)."
            }
        }
    }
}
