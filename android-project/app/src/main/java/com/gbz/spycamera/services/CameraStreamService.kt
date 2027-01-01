package com.gbz.spycamera.services

import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.gbz.spycamera.GbzSpyCameraApp
import com.gbz.spycamera.MainActivity
import com.gbz.spycamera.R

/**
 * Mandatory foreground service keeping active camera sharing unmistakable and
 * providing a persistent notification with an instant Stop Streaming action.
 */
class CameraStreamService : Service() {
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            onStopRequested?.invoke()
            return START_NOT_STICKY
        }

        val viewerLabel = intent?.getStringExtra(EXTRA_VIEWER_NAME) ?: "Waiting for approved viewer"
        val profileLabel = intent?.getStringExtra(EXTRA_PROFILE_LABEL) ?: "720p · 30 fps"

        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, CameraStreamService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(this, GbzSpyCameraApp.CHANNEL_STREAMING)
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentTitle("GBZ Spy Camera — Camera Active")
            .setContentText("$viewerLabel · $profileLabel")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openAppIntent)
            .addAction(
                android.R.drawable.ic_media_pause,
                getString(R.string.action_stop_streaming),
                stopIntent
            )
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                GbzSpyCameraApp.NOTIFICATION_STREAMING_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
            )
        } else {
            startForeground(GbzSpyCameraApp.NOTIFICATION_STREAMING_ID, notification)
        }

        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.gbz.spycamera.action.START_STREAMING"
        const val ACTION_STOP = "com.gbz.spycamera.action.STOP_STREAMING"
        const val EXTRA_VIEWER_NAME = "extra_viewer_name"
        const val EXTRA_PROFILE_LABEL = "extra_profile_label"

        @Volatile
        var onStopRequested: (() -> Unit)? = null
    }
}
