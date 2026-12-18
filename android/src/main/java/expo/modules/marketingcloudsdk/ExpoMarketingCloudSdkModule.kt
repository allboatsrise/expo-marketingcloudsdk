package expo.modules.marketingcloudsdk

import com.facebook.react.bridge.ReadableMap
import com.salesforce.marketingcloud.InitializationStatus
import com.salesforce.marketingcloud.MCLogListener
import com.salesforce.marketingcloud.MarketingCloudSdk
import com.salesforce.marketingcloud.inboxfeature.InboxFeature
import com.salesforce.marketingcloud.inboxfeature.InboxMessageManager
import com.salesforce.marketingcloud.inboxmodels.InboxMessage
import com.salesforce.marketingcloud.sfmcsdk.SFMCSdk
import com.salesforce.marketingcloud.sfmcsdk.components.events.Event
import com.salesforce.marketingcloud.sfmcsdk.components.events.EventManager
import com.salesforce.marketingcloud.sfmcsdk.components.logging.LogLevel
import com.salesforce.marketingcloud.sfmcsdk.components.logging.LogListener
import com.salesforce.marketingcloud.pushfeature.PushFeature
import com.salesforce.marketingcloud.pushfeature.PushFeatureInitializationStatus
import com.salesforce.marketingcloud.registration.Registration
import com.salesforce.marketingcloud.registration.RegistrationManager.RegistrationEventListener
import expo.modules.kotlin.Promise
import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition
import kotlinx.serialization.json.*
import java.text.SimpleDateFormat


class ExpoMarketingCloudSdkModule : Module() {
  private var defaultLogLevel : Int = MCLogListener.WARN
  private var inboxResponseListener : InboxMessageManager.InboxResponseListener? = null
  private var registrationListener : RegistrationEventListener? = null

  // Each module class must implement the definition function. The definition consists of components
  // that describes the module's functionality and behavior.
  // See https://docs.expo.dev/modules/module-api for more details about available components.
  override fun definition() = ModuleDefinition {
    // Sets the name of the module that JavaScript code will use to refer to the module. Takes a string as an argument.
    // Can be inferred from module's class name, but it's recommended to set it explicitly for clarity.
    // The module will be accessible from `requireNativeModule('ExpoMarketingCloudSdk')` in JavaScript.
    Name("ExpoMarketingCloudSdk")

    // Defines event names that the module can send to JavaScript.
    Events("onLog", "onInboxResponse", "onRegistrationResponseSucceeded")

    AsyncFunction("isPushEnabled") { promise: Promise ->
      whenPushFeatureReady(promise) { push -> promise.resolve(push.getPushMessageManager().isPushEnabled()) }
    }

    AsyncFunction("enablePush") { promise: Promise ->
      whenPushFeatureReady(promise) { mp ->
        mp.getPushMessageManager().enablePush()
        promise.resolve(mp.getPushMessageManager().isPushEnabled())
      }
    }

    AsyncFunction("disablePush") { promise: Promise ->
      whenPushFeatureReady(promise) { mp ->
        mp.getPushMessageManager().disablePush()
        promise.resolve(mp.getPushMessageManager().isPushEnabled())
      }
    }

    AsyncFunction("getSystemToken") { promise: Promise ->
      whenPushFeatureReady(promise) { mp -> promise.resolve(mp.getPushMessageManager().getPushToken()) }
    }

    AsyncFunction("setSystemToken") {token: String, promise: Promise ->
      whenPushFeatureReady(promise) { mp ->
        mp.getPushMessageManager().setPushToken(token)
        promise.resolve(mp.getPushMessageManager().getPushToken())
      }
    }

    AsyncFunction("getDeviceID") { promise: Promise ->
      whenEngagementReady(promise) { mp -> promise.resolve(mp.registrationManager.deviceId) }
    }

    AsyncFunction("getAttributes") { promise: Promise ->
      whenEngagementReady(promise) { mp -> promise.resolve(mp.registrationManager.attributes)}
    }

    AsyncFunction("setAttribute") {key: String, value: String, promise: Promise ->
      SFMCSdk.requestSdk { sdk ->
        if (!sdk.identity.edit { attributes.put(key, value) }) {
          promise.reject("ERR_SFMC_IDENTITY", "Failed to set the profile attribute", null)
          return@requestSdk
        }
        whenEngagementReady(promise) { mp -> promise.resolve(mp.registrationManager.attributes)}
      }
    }

    AsyncFunction("clearAttribute") {key: String, promise: Promise ->
      SFMCSdk.requestSdk { sdk ->
        if (!sdk.identity.edit { attributes.clear(key) }) {
          promise.reject("ERR_SFMC_IDENTITY", "Failed to clear the profile attribute", null)
          return@requestSdk
        }
        whenEngagementReady(promise) { mp -> promise.resolve(mp.registrationManager.attributes)}
      }
    }

    AsyncFunction("addTag") {tag: String, promise: Promise ->
      whenEngagementReady(promise) { mp ->
        mp.registrationManager.edit().addTag(tag).commit()
        promise.resolve(mp.registrationManager.tags)
      }
    }

    AsyncFunction("removeTag") {tag: String, promise: Promise ->
      whenEngagementReady(promise) { mp ->
        mp.registrationManager.edit().removeTag(tag).commit()
        promise.resolve(mp.registrationManager.tags)
      }
    }

    AsyncFunction("getTags") { promise: Promise ->
      whenEngagementReady(promise) { mp -> promise.resolve(mp.registrationManager.tags)}
    }

    AsyncFunction("setContactKey") { contactKey: String, promise: Promise ->
      SFMCSdk.requestSdk { sdk ->
        if (!sdk.identity.edit { profileId = contactKey }) {
          promise.reject("ERR_SFMC_IDENTITY", "Failed to set the contact key", null)
          return@requestSdk
        }

        whenEngagementReady(promise) {mp -> promise.resolve(mp.registrationManager.contactKey)}
      }
    }

    AsyncFunction("getContactKey") { promise: Promise ->
      whenEngagementReady(promise) {mp -> promise.resolve(mp.registrationManager.contactKey)}
    }

    AsyncFunction("getSdkState") { promise: Promise ->
      SFMCSdk.requestSdk { sdk -> promise.resolve(sdk.getSdkState().toString()) }
    }

    AsyncFunction("track") {name: String, attributes: ReadableMap, promise: Promise ->
      val attributeMap = HashMap(
        attributes.toHashMap().filterValues { it != null }
          .mapValues { it.value!! }
      )
      val event = EventManager.customEvent(name, attributeMap)
      SFMCSdk.track(event)
      promise.resolve(true)
    }

    AsyncFunction("deleteMessage") { messageId: String, promise: Promise ->
      whenInboxFeatureReady(promise) {
        it.deleteMessage(messageId)
        promise.resolve(null)
      }
    }

    AsyncFunction("getDeletedMessageCount") { promise: Promise ->
      whenInboxFeatureReady(promise) { manager -> promise.resolve(manager.getDeletedMessageCount()) }
    }

    AsyncFunction("getDeletedMessages") { promise: Promise ->
      whenInboxFeatureReady(promise) { manager -> promise.resolve(messagesToJSValue(manager.getDeletedMessages())) }
    }

    AsyncFunction("getMessageCount") { promise: Promise ->
      whenInboxFeatureReady(promise) { manager -> promise.resolve(manager.getMessageCount()) }
    }

    AsyncFunction("getMessages") { promise: Promise ->
      whenInboxFeatureReady(promise) { manager -> promise.resolve(messagesToJSValue(manager.getMessages())) }
    }

    AsyncFunction("getReadMessageCount") { promise: Promise ->
      whenInboxFeatureReady(promise) { manager -> promise.resolve(manager.getReadMessageCount()) }
    }

    AsyncFunction("getReadMessages") { promise: Promise ->
      whenInboxFeatureReady(promise) { manager -> promise.resolve(messagesToJSValue(manager.getReadMessages())) }
    }

    AsyncFunction("getUnreadMessageCount") { promise: Promise ->
      whenInboxFeatureReady(promise) { manager -> promise.resolve(manager.getUnreadMessageCount()) }
    }

    AsyncFunction("getUnreadMessages") { promise: Promise ->
      whenInboxFeatureReady(promise) { manager -> promise.resolve(messagesToJSValue(manager.getUnreadMessages())) }
    }

    AsyncFunction("markAllMessagesDeleted") { promise: Promise ->
      whenInboxFeatureReady(promise) {
        it.markAllMessagesDeleted()
        promise.resolve(null)
      }
    }

    AsyncFunction("markAllMessagesRead") { promise: Promise ->
      whenInboxFeatureReady(promise) {
        it.markAllMessagesRead()
        promise.resolve(null)
      }
    }

    AsyncFunction("refreshInbox") { promise: Promise ->
      whenInboxFeatureReady(promise) { manager ->
        lateinit var listener: InboxMessageManager.InboxRefreshListener
        listener = InboxMessageManager.InboxRefreshListener { successful, _ ->
          promise.resolve(successful)
          manager.unregisterInboxRefreshListener(listener)
        }
        manager.refreshInbox(listener)
      }
    }

    AsyncFunction("setMessageRead") { messageId: String, promise: Promise ->
      whenInboxFeatureReady(promise) {
        it.setMessageRead(messageId)
        promise.resolve(null)
      }
    }

    AsyncFunction("trackMessageOpened") { messageId: String, promise: Promise ->
      whenInboxFeatureReady(promise) { manager ->
        val message = manager.getMessages().find { m -> m.id == messageId }
        if (message != null) {
          manager.trackMessageOpenEvent(message)
        }
        promise.resolve(message != null)
      }
    }

    AsyncFunction("isAnalyticsEnabled") { promise: Promise ->
      whenEngagementReady(promise) { mp -> promise.resolve(mp.analyticsManager.areAnalyticsEnabled()) }
    }

    AsyncFunction("enableAnalytics") { promise: Promise ->
      whenEngagementReady(promise) { mp ->
        mp.analyticsManager.enableAnalytics()
        promise.resolve(mp.analyticsManager.areAnalyticsEnabled())
      }
    }

    AsyncFunction("disableAnalytics") { promise: Promise ->
      whenEngagementReady(promise) { mp ->
        mp.analyticsManager.disableAnalytics()
        promise.resolve(mp.analyticsManager.areAnalyticsEnabled())
      }
    }

    AsyncFunction("startObserving") {eventName: String? ->
      when (eventName) {
        "onLog" -> {
          defaultLogLevel = MarketingCloudSdk.getLogLevel()

          SFMCSdk.setLogging(LogLevel.DEBUG, object : LogListener.AndroidLogger() {
            override fun out(level: LogLevel, tag: String, message: String, throwable: Throwable?) {
              sendEvent("onLog", mapOf(
                "level" to level.toString(),
                "subsystem" to tag,
                "category" to tag,
                "message" to message,
                "stackTrace" to throwable?.toString()
              ))
              super.out(level, tag, message,  throwable)
            }
          })

          MarketingCloudSdk.setLogLevel(MCLogListener.DEBUG)
          MarketingCloudSdk.setLogListener(object : MCLogListener.AndroidLogListener() {
            override fun out(level: Int, tag: String, message: String, throwable: Throwable?) {
              sendEvent("onLog", mapOf(
                "level" to when (level) {
                  MCLogListener.VERBOSE -> "VERBOSE"
                  MCLogListener.DEBUG -> "DEBUG"
                  MCLogListener.WARN -> "WARN"
                  MCLogListener.INFO -> "INFO"
                  MCLogListener.ERROR -> "ERROR"
                  else -> "DEBUG"
                },
                "subsystem" to tag,
                "category" to tag,
                "message" to message,
                "stackTrace" to throwable?.toString()
              ))
              super.out(level, tag, message,  throwable)
            }
          })
        }

        "onInboxResponse" -> {
          whenInboxFeatureReady(null) { manager ->
            if (inboxResponseListener == null) {
              val listener = object: InboxMessageManager.InboxResponseListener {
                override fun onInboxMessagesChanged(messages: List<InboxMessage>, source: Event.Producer) {
                  sendEvent("onInboxResponse", mapOf(
                          "messages" to messagesToJSValue(messages)
                  ))
                }
              }

              manager.registerInboxResponseListener(listener)
              inboxResponseListener = listener
            }
          }
        }

        "onRegistrationResponseSucceeded" -> {
          whenEngagementReady(null) { mp ->
            if (registrationListener == null) {
              val listener = object: RegistrationEventListener {
                override fun onRegistrationReceived(it: Registration) {
                  sendEvent("onRegistrationResponseSucceeded", mapOf(
                    "response" to mapOf(
                      "etAppId" to it.appId,
                      "appVersion" to it.appVersion,
                      "attributes" to it.attributes,
                      "subscriberKey" to it.contactKey,
                      "deviceID" to it.deviceId,
                      "dst" to it.dst,
                      "hwid" to it.hwid,
                      "locale" to it.locale,
                      "locationEnabled" to it.locationEnabled,
                      "platform" to it.platform,
                      "platformVersion" to it.platformVersion,
                      "proximityEnabled" to it.proximityEnabled,
                      "pushEnabled" to it.pushEnabled,
                      "sdkVersion" to it.sdkVersion,
                      "signedString" to it.signedString,
                      "systemToken" to it.systemToken,
                      "tags" to it.tags,
                      "timeZone" to it.timeZone
                    )
                  ))
                }
              }


              mp.registrationManager.registerForRegistrationEvents(listener)
              registrationListener = listener
            }
          }
        }
      }
    }

    AsyncFunction("stopObserving") {eventName: String? ->

      when (eventName) {
        "onLog" -> {
          SFMCSdk.setLogging(when(defaultLogLevel) {
            MCLogListener.VERBOSE -> LogLevel.DEBUG
            MCLogListener.DEBUG -> LogLevel.DEBUG
            MCLogListener.WARN -> LogLevel.WARN
            MCLogListener.INFO -> LogLevel.DEBUG
            MCLogListener.ERROR -> LogLevel.ERROR
            else -> LogLevel.DEBUG
          }, LogListener.AndroidLogger())

          MarketingCloudSdk.setLogLevel(defaultLogLevel)
          MarketingCloudSdk.setLogListener(MCLogListener.AndroidLogListener())
        }

        "onInboxResponse" -> {
          val listener = inboxResponseListener
          if (listener != null) {
            inboxResponseListener = null
            whenInboxFeatureReady(null) { manager ->
              manager.unregisterInboxResponseListener(listener)
            }
          }
        }

        "onRegistrationResponseSucceeded" -> {
          val listener2 = registrationListener
          if (listener2 != null) {
            registrationListener = null
            whenEngagementReady(null) { mp ->
              try {
                mp.registrationManager.unregisterForRegistrationEvents(listener2)
              } catch (ex: Throwable) {
                throw ex
              }
            }
          }
        }
      }
    }
  }

  private fun whenEngagementReady(promise: Promise?, callback: (mp: MarketingCloudSdk) -> Unit) {
    MarketingCloudSdk.requestSdk { mp ->
      if (mp.initializationStatus.status == InitializationStatus.Status.FAILED) {
        if (promise != null) {
          promise.reject("ERR_SFMC_SDK_INIT", "Marketing Cloud SDK failed to initialize", null)
        } else {
          android.util.Log.e("expo-marketingcloudsdk", "Marketing Cloud SDK failed to initialize")
        }
      } else {
        callback(mp)
      }
    }
  }

  private fun whenPushFeatureReady(promise: Promise, callback: (push: PushFeature) -> Unit) {
    PushFeature.requestSdk { push ->
      val status = push.getInitializationStatus()
      if (status == null || status.status == PushFeatureInitializationStatus.Status.FAILED) {
        promise.reject("ERR_SFMC_SDK_INIT", "Marketing Cloud Push Feature failed to initialize", null)
      } else {
        callback(push)
      }
    }
  }

  private fun whenInboxFeatureReady(promise: Promise?, callback: (manager: InboxMessageManager) -> Unit) {
    if (!InboxFeature.isReady()) {
      if (promise != null) {
        promise.reject("ERR_SFMC_SDK_INIT", "Marketing Cloud Inbox feature failed to initialize", null)
      } else {
        android.util.Log.e("expo-marketingcloudsdk", "Marketing Cloud Inbox feature failed to initialize")
      }
      return
    }

    InboxFeature.requestSdk { inboxFeature ->
      callback(inboxFeature.getInboxMessageManager())
    }
  }

  private fun messagesToJSValue(messages: List<InboxMessage>): List<Map<String, Any?>> {
    val dateFormatter = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'")

    return messages.map {
      val media = it.media
      val notification = it.notificationMessage
      val custom = it.custom

      mapOf(
        "alert" to notification?.alert,
        "custom" to if (custom != null) Json.decodeFromString(ExpoMarketingCloudSdkKotlinxGenericMapSerializer, custom) else null,
        "customKeys" to it.customKeys,
        "deleted" to it.deleted,
        "endDateUtc" to it.endDateUtc?.let(dateFormatter::format),
        "id" to it.id,
        "inboxMessage" to it.inboxMessage?.text,
        "inboxMessageType" to it.messageType.index + 1,
        "inboxSubtitle" to it.subtitle?.text,
        "media" to if (media != null) mapOf(
          "url" to media.url,
          "altText" to media.altText,
        ) else null,
        "read" to it.read,
        "sendDateUtc" to it.sendDateUtc?.let(dateFormatter::format),
        "sound" to it.sound,
        "startDateUtc" to it.startDateUtc?.let(dateFormatter::format),
        "subject" to it.subject?.text,
        "subtitle" to notification?.subtitle,
        "title" to notification?.title,
        "url" to it.action.value,
      )
    }
  }
}
