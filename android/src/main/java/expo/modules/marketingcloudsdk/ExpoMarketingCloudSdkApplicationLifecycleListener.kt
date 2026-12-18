package expo.modules.marketingcloudsdk

import android.app.Application
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import com.salesforce.marketingcloud.MCLogListener
import com.salesforce.marketingcloud.MarketingCloudConfig
import com.salesforce.marketingcloud.MarketingCloudSdk
import com.salesforce.marketingcloud.inboxfeature.config.InboxFeatureConfig
import com.salesforce.marketingcloud.pushfeature.config.PushFeatureConfig
import com.salesforce.marketingcloud.pushfeature.notifications.NotificationCustomizationOptions
import com.salesforce.marketingcloud.pushfeature.notifications.NotificationManager
import com.salesforce.marketingcloud.sfmcsdk.SFMCSdk
import com.salesforce.marketingcloud.sfmcsdk.SFMCSdkModuleConfig
import com.salesforce.marketingcloud.sfmcsdk.components.logging.LogLevel
import com.salesforce.marketingcloud.sfmcsdk.components.logging.LogListener
import expo.modules.core.interfaces.ApplicationLifecycleListener
import expo.modules.notifications.notifications.presentation.builders.ExpoNotificationBuilder.Companion.META_DATA_DEFAULT_COLOR_KEY
import kotlin.random.Random


class ExpoMarketingCloudSdkApplicationLifecycleListener : ApplicationLifecycleListener {
  override fun onCreate(application: Application) {
    // Initialize logging _before_ initializing the SDK to avoid losing valuable debugging information.
    if(getDebug(application)) {
      SFMCSdk.setLogging(LogLevel.DEBUG, LogListener.AndroidLogger())
      MarketingCloudSdk.setLogLevel(MCLogListener.VERBOSE)
      MarketingCloudSdk.setLogListener(MCLogListener.AndroidLogListener())
      MarketingCloudSdk.requestSdk { engagement ->
        engagement.registrationManager.registerForRegistrationEvents {
          Log.i("~#SFMC-expo", "Registration: $it")
        }
      }
    }

    // Configure Salesforce Marketing Cloud SDK
    SFMCSdk.configure(application, SFMCSdkModuleConfig.build {
      engagementModuleConfig = MarketingCloudConfig.builder().apply {
        setApplicationId(getAppId(application))
        if(getMid(application) != "") setMid(getMid(application))
        setAccessToken(getAccessToken(application))
        setAnalyticsEnabled(getAnalyticsEnabled(application))
        setMarketingCloudServerUrl(getServerUrl(application))
        setDelayRegistrationUntilContactKeyIsSet(getDelayRegistrationUntilContactKeyIsSet(application))
      }.build(application)
      inboxFeatureModuleConfig = InboxFeatureConfig.builder().apply {
        setInboxEnabled(getInboxEnabled(application))
        setMarkMessageReadOnInboxNotificationOpen(getMarkMessageReadOnInboxNotificationOpen(application))
      }.build()
      pushFeatureModuleConfig = PushFeatureConfig.builder().apply {
        if(getSenderId(application) != "") setSenderId(getSenderId(application))
        setNotificationCustomizationOptions(
          NotificationCustomizationOptions.create { context, notificationMessage ->
            val builder = NotificationManager.getDefaultNotificationBuilder(
              context,
              notificationMessage,
              NotificationManager.createDefaultNotificationChannel(context),
              R.drawable.notification_icon
            )

            getColor(context)?.let { builder.color = it.toInt() }

            builder.setContentIntent(
              NotificationManager.redirectIntentForAnalytics(
                context,
                PendingIntent.getActivity(
                  context,
                  Random.Default.nextInt(),
                  context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
                    putExtra("google.message_id", notificationMessage.id)
                    putExtra("alert", notificationMessage.alert)
                    putExtra("custom", notificationMessage.custom)
                    putExtra("customKeys", HashMap(notificationMessage.customKeys))
                    putExtra("id", notificationMessage.id)
                    putExtra("mediaAltText", notificationMessage.mediaAltText)
                    putExtra("mediaUrl", notificationMessage.mediaUrl)
                    putExtra("payload", notificationMessage.payload?.let { HashMap(it) })
                    putExtra("region", notificationMessage.region)
                    putExtra("requestId", notificationMessage.requestId)
                    putExtra("sound", notificationMessage.sound)
                    putExtra("soundName", notificationMessage.soundName)
                    putExtra("subtitle", notificationMessage.subtitle)
                    putExtra("title", notificationMessage.title)
                    putExtra("trigger", notificationMessage.trigger)
                    putExtra("type", notificationMessage.type)
                    putExtra("url", notificationMessage.url)
                  },
                  PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                ),
                notificationMessage,
                true
              )
            )
          }
        )
      }.build()
    }) { initStatus ->
      // TODO handle initialization status
      Log.e("SMFCSdk: initStatus", initStatus.toString())
    }
  }
  
  private fun getDebug(context: Context): Boolean = context.resources.getString(R.string.expo_marketingcloudsdk_debug) == "true"
  private fun getAppId(context: Context): String = context.resources.getString(R.string.expo_marketingcloudsdk_app_id)
  private fun getMid(context: Context): String = context.resources.getString(R.string.expo_marketingcloudsdk_mid)
  private fun getAccessToken(context: Context): String = context.resources.getString(R.string.expo_marketingcloudsdk_access_token)
  private fun getServerUrl(context: Context): String = context.resources.getString(R.string.expo_marketingcloudsdk_server_url)
  private fun getSenderId(context: Context): String = context.resources.getString(R.string.expo_marketingcloudsdk_sender_id)
  private fun getAnalyticsEnabled(context: Context): Boolean = context.resources.getString(R.string.expo_marketingcloudsdk_analytics_enabled) == "true"
  private fun getDelayRegistrationUntilContactKeyIsSet(context: Context): Boolean = context.resources.getString(R.string.expo_marketingcloudsdk_delay_registration_until_contact_key_is_set) == "true"
  private fun getInboxEnabled(context: Context): Boolean = context.resources.getString(R.string.expo_marketingcloudsdk_inbox_enabled) == "true"
  private fun getMarkMessageReadOnInboxNotificationOpen(context: Context): Boolean = context.resources.getString(R.string.expo_marketingcloudsdk_mark_message_read_on_inbox_notification_open) == "true"

  /**
   * Based on @see https://github.com/expo/expo/blob/18c8300c2c09f1164eec8a04e760d2cb8cf05a83/packages/expo-notifications/android/src/main/java/expo/modules/notifications/notifications/presentation/builders/ExpoNotificationBuilder.kt#L364-L397
   */
  private fun getColor(context: Context): Number? {
    try {
      val ai = context.packageManager.getApplicationInfo(
        context.packageName,
        PackageManager.GET_META_DATA
      )
      if (ai.metaData.containsKey(META_DATA_DEFAULT_COLOR_KEY)) {
        return context.resources.getColor(
          ai.metaData.getInt(META_DATA_DEFAULT_COLOR_KEY),
          null
        )
      }
    } catch (e: Exception) {
      Log.e(
        "expo-marketingcloudsdk",
        "Could not fetched default notification color.",
        e
      )
    }

    // No custom color
    return null
  }
}
