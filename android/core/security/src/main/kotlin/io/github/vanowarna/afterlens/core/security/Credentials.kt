package io.github.vanowarna.afterlens.core.security

import java.security.SecureRandom

/** RTSP login. [toString] never shows the password, so it is safe in logs. */
data class Credentials(val username: String, val password: String) {
    override fun toString(): String = "Credentials(username=$username, password=***)"

    companion object {
        const val DEFAULT_USERNAME = "afterlens"

        // No 0/o, 1/l/i: people type these passwords from the phone screen into VLC or an NVR.
        private const val ALPHABET = "abcdefghjkmnpqrstuvwxyz23456789"
        private const val GROUPS = 4
        private const val GROUP_LENGTH = 4

        /**
         * A new random password such as `k7mq-x2pd-9fhw-3tna`: 16 characters from a 31-letter
         * alphabet (about 79 bits). Safe in RTSP URLs without escaping.
         */
        fun generate(random: SecureRandom = SecureRandom()): Credentials {
            val password = (1..GROUPS).joinToString("-") {
                (1..GROUP_LENGTH).map { ALPHABET[random.nextInt(ALPHABET.length)] }.joinToString("")
            }
            return Credentials(DEFAULT_USERNAME, password)
        }
    }
}
