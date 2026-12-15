package expo.modules.marketingcloudsdk.service

import android.util.Log
import com.google.firebase.messaging.RemoteMessage
import com.salesforce.marketingcloud.pushfeature.PushFeature
import com.salesforce.marketingcloud.pushfeature.push.PushMessageManager
import expo.modules.notifications.service.ExpoFirebaseMessagingService

open class ExpoFirebaseMessagingService : ExpoFirebaseMessagingService() {
  override fun onMessageReceived(remoteMessage: RemoteMessage) {
    if (PushMessageManager.isMarketingCloudPush(remoteMessage)) {
      PushFeature.requestSdk {
        val status = it.getInitializationStatus()
        if (status == null || !status.isUsable) {
          Log.e("expo-marketingcloudsdk", "Marketing Cloud Push Feature is unavailable")
          return@requestSdk
        }
        it.getPushMessageManager().handleMessage(remoteMessage)
      }
    } else {
      super.onMessageReceived(remoteMessage)
    }
  }
}