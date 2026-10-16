package io.github.vanowarna.afterlens

import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import io.github.vanowarna.afterlens.core.server.RtspStreamEngine

/**
 * A SurfaceView that shows what the engine streams. The engine draws into it from its GL thread;
 * when the view goes away (STOP, screen change) streaming continues without a preview.
 */
@Composable
fun CameraPreview(engine: RtspStreamEngine, modifier: Modifier = Modifier) {
    AndroidView(
        factory = { context ->
            SurfaceView(context).apply {
                holder.addCallback(
                    object : SurfaceHolder.Callback {
                        override fun surfaceCreated(holder: SurfaceHolder) = Unit

                        override fun surfaceChanged(
                            holder: SurfaceHolder,
                            format: Int,
                            width: Int,
                            height: Int
                        ) {
                            engine.attachPreview(holder.surface, width, height)
                        }

                        override fun surfaceDestroyed(holder: SurfaceHolder) {
                            engine.detachPreview(holder.surface)
                        }
                    }
                )
            }
        },
        modifier = modifier.testTag("camera_preview")
    )
}
