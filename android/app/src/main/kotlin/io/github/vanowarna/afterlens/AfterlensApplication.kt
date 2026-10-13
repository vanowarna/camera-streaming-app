package io.github.vanowarna.afterlens

import android.app.Application
import android.util.Log
import io.github.vanowarna.afterlens.core.common.LogLevel
import io.github.vanowarna.afterlens.core.common.LogSink
import io.github.vanowarna.afterlens.core.common.Logger

class AfterlensApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        Logger.install(LogcatSink)
        container = AppContainer(this)
        Logger.i("App", "Afterlens ${BuildConfig.VERSION_NAME} started")
    }
}

/** Sends redacted log lines to Logcat under the tag "Afterlens/<module tag>". */
private object LogcatSink : LogSink {
    override fun write(level: LogLevel, tag: String, message: String, throwable: Throwable?) {
        val fullTag = "Afterlens/$tag"
        when (level) {
            LogLevel.VERBOSE -> Log.v(fullTag, message, throwable)
            LogLevel.DEBUG -> Log.d(fullTag, message, throwable)
            LogLevel.INFO -> Log.i(fullTag, message, throwable)
            LogLevel.WARN -> Log.w(fullTag, message, throwable)
            LogLevel.ERROR -> Log.e(fullTag, message, throwable)
        }
    }
}
