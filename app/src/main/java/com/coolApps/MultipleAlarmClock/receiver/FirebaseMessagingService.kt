package com.coolApps.MultipleAlarmClock.receiver

import android.annotation.SuppressLint
import android.app.Service
import com.coolApps.MultipleAlarmClock.presentation.logD
import com.coolApps.MultipleAlarmClock.util.Analytics
import com.coolApps.MultipleAlarmClock.util.NotificationChannelType
import com.coolApps.MultipleAlarmClock.util.NotificationHandler
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.android.ServiceKey

@SuppressLint("MissingFirebaseInstanceTokenRefresh")
@Inject
@ContributesIntoMap(AppScope::class, binding<Service>())
@ServiceKey
class FirebaseMessagingService(
	private val analytics: Analytics,
	private val notificationHandler: NotificationHandler,
) : FirebaseMessagingService() {

	override fun onRegistered(firebaseID: String) {
		super.onRegistered(firebaseID)
		// send this to server
		logD("got new token $firebaseID")
		sendRegistrationToPostHog(firebaseID)
	}

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)

        val title = remoteMessage.notification?.title
            ?: remoteMessage.data["title"]
            ?: return

        val message = remoteMessage.notification?.body
            ?: remoteMessage.data["body"]
            ?: remoteMessage.data["message"]
            ?: return

        logD("title:$title, message: $message and  remoteMessage:  $remoteMessage ")

        showNotification(title, message)
        analytics.captureEvent("fcm_message_received",
			mapOf(
				"title" to title,
				"message" to message,
				"remoteMessage" to remoteMessage.toString()
			)
		)

    }

    private fun showNotification(title: String, message: String) {
        val notification = notificationHandler.build(
            notificationChannel = NotificationChannelType.PushNotification,
            notificationTitle = title,
            notificationText = message
        )
        notificationHandler.show(notification)
    }


    private fun sendRegistrationToPostHog(fid: String) {
		logD("[FirebaseMessagingService] in sendRegistrationToPostHog and fid: $fid")
		analytics.setFcmToken(fid)
    }
}
