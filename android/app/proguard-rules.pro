# Project-specific R8 rules for the release build (doc 12 §7). Libraries ship their own consumer
# rules (AndroidX, Compose, kotlinx-coroutines, Ktor); this file only covers what they don't.
# Reviewed 2026-11-14 against RootEncoder 2.8.1, Ktor 3.5.2 and Bouncy Castle 1.84 sources/jars.

# --- Readable names ---------------------------------------------------------------------------
# Afterlens is open source, so renaming classes hides nothing and costs readable crash and
# diagnostics reports. The code also relies on real class names in two places:
# RtspStreamEngine.isFromMicrophone() matches stack frames by RootEncoder's package name, and the
# diagnostics report prints StreamState class names. Shrinking and optimisation stay on.
-dontobfuscate
-keepattributes SourceFile,LineNumberTable

# --- RootEncoder (com.pedro.*, JitPack) ---------------------------------------------------------
# It ships no consumer rules. Its sources (2.8.1) use no reflection, no JNI and no ServiceLoader,
# so R8 would be correct without this rule; we keep it whole anyway because the streaming engine
# has not been tested on phones as an R8 build yet (conservative for v1; revisit after v1.0).
# The WHIP module is excluded: we never use it, and keeping it would pull in Bouncy Castle.
-keep class !com.pedro.whip.**,com.pedro.** { *; }

# --- Classes that do not exist on Android, referenced only by code we never run -----------------
# AGP fails the build on missing classes. Each line names the library and why it is safe.
# Ktor (via RootEncoder): io.ktor.util.debug.IntellijIdeaDebugDetector asks the JVM's
# ManagementFactory whether a desktop debugger is attached. No class in the Ktor modules we ship
# (utils, io, http, network, network-tls) calls it.
-dontwarn java.lang.management.ManagementFactory
-dontwarn java.lang.management.RuntimeMXBean
# Bouncy Castle (via RootEncoder's WHIP module): the LDAP certificate store uses JNDI.
# Afterlens never uses WHIP or LDAP.
-dontwarn javax.naming.**
