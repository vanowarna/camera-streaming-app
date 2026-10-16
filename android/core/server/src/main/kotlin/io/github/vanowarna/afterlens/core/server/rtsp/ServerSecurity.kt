/*
 * Copyright (C) 2024 pedroSG94.
 * Copyright (C) 2026 The Afterlens authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * Forked from pedroSG94/RTSP-Server 1.4.3 (commit 3b54a59). Changes are listed in
 * android/core/server/src/main/kotlin/io/github/vanowarna/afterlens/core/server/rtsp/README.md.
 */
package io.github.vanowarna.afterlens.core.server.rtsp

import io.github.vanowarna.afterlens.core.security.AuthThrottle
import io.github.vanowarna.afterlens.core.security.DigestAuthenticator

/**
 * Who may watch (doc 07 §3, §5).
 *
 * @param authenticator Digest login; null means no password (debug test pattern only).
 * @param maxClients viewers served at once; more are refused with 503.
 * @param acceptConnection decides from the connection's local address whether to serve it at all
 *   (no mobile data, no VPN).
 * @param path the only stream path served (`live` → `rtsp://host:port/live`); others get 404.
 */
class ServerSecurity(
    val authenticator: DigestAuthenticator?,
    val path: String = "live",
    val throttle: AuthThrottle = AuthThrottle(),
    val maxClients: Int = 4,
    val acceptConnection: (local: java.net.InetAddress) -> Boolean = { true }
)
