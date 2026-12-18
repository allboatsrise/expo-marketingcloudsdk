import ExpoModulesCore
import SFMCSDK
import MarketingCloudSDK
import PushFeatureSDK
import InboxFeatureSDK

let onLogEvent = "onLog"
let onInboxResponseEvent = "onInboxResponse"
let onRegistrationResponseSucceededEvent = "onRegistrationResponseSucceeded"

public class ExpoMarketingCloudSdkModule: Module, ExpoMarketingCloudSdkLoggerDelegate, InboxResponseDelegate {
  private var logger: ExpoMarketingCloudSdkLogger?
  private var defaultLogLevel: LogLevel = LogLevel.none
  
  // Each module class must implement the definition function. The definition consists of components
  // that describes the module's functionality and behavior.
  // See https://docs.expo.dev/modules/module-api for more details about available components.
  public func definition() -> ModuleDefinition {
    // Sets the name of the module that JavaScript code will use to refer to the module. Takes a string as an argument.
    // Can be inferred from module's class name, but it's recommended to set it explicitly for clarity.
    // The module will be accessible from `requireNativeModule('ExpoMarketingCloudSdk')` in JavaScript.
    Name("ExpoMarketingCloudSdk")

    // Defines event names that the module can send to JavaScript.
    Events(onLogEvent, onInboxResponseEvent, onRegistrationResponseSucceededEvent)
      
    // Event: onLogEvent
    OnStartObserving(onLogEvent) {
      if (logger == nil) {
        self.logger = ExpoMarketingCloudSdkLogger()
        self.logger!.delegate = self
      }
      defaultLogLevel = SFMCSdk.getLogLevel()
      SFMCSdk.setLogger(logLevel: .debug, logOutputter: self.logger!)
    }
    OnStopObserving(onLogEvent) {
      SFMCSdk.setLogger(logLevel: defaultLogLevel)
    }
    
    // Event: onInboxResponseEvent
    OnStartObserving(onInboxResponseEvent) {
      InboxFeature.requestSdk { inbox in
        guard let inbox else {
          log.warn("[expo-marketingcloudsdk] Marketing Cloud Inbox feature is unavailable.")
          return
        }
        inbox.registerInboxResponseDelegate(self)
      }
    }
    OnStopObserving(onInboxResponseEvent) {
      InboxFeature.requestSdk { inbox in
        inbox?.unregisterInboxResponseDelegate(self)
      }
    }
    
    // Event: onRegistrationResponseSucceededEvent
    OnStartObserving(onRegistrationResponseSucceededEvent) {
      self.withEngagement { mp in
        mp.setRegistrationCallback() { response in
          self.sendEvent("onRegistrationResponseSucceeded", ["response": response])
        }
      }
    }
    OnStopObserving(onRegistrationResponseSucceededEvent) {
      self.withEngagement { mp in
        mp.unsetRegistrationCallback()
      }
    }

    AsyncFunction("isPushEnabled") { (promise: Promise) in
      self.withPushFeature(promise: promise) { push in
        promise.resolve(push.isPushEnabled())
      }
    }

    AsyncFunction("enablePush") { (promise: Promise) in
      self.withPushFeature(promise: promise) { push in
        push.setPushEnabled(pushEnabled: true)
        promise.resolve(push.isPushEnabled())
      }
    }

    AsyncFunction("disablePush") { (promise: Promise) in
      self.withPushFeature(promise: promise) { push in
        push.setPushEnabled(pushEnabled: false)
        promise.resolve(push.isPushEnabled())
      }
    }

    AsyncFunction("getSystemToken") { (promise: Promise) in
      self.withPushFeature(promise: promise) { push in
        promise.resolve(push.deviceToken())
      }
    }
    
    AsyncFunction("setSystemToken") { (token: String, promise: Promise) in
      do {
        let token = try ExpoMarketingCloudSdkDeviceToken.init(hexString: token)
        
        self.withPushFeature(promise: promise) { push in
          push.setDeviceToken(token.data)
          promise.resolve(push.deviceToken())
        }
      } catch {
        promise.reject("invalid-hex-token", "Failed to convert token to data type")
      }
    }

    AsyncFunction("getDeviceID") { (promise: Promise) in
      self.withEngagement(promise: promise) { mp in
        promise.resolve(mp.deviceIdentifier())
      }
    }

    AsyncFunction("getAttributes") { (promise: Promise) in
      self.withEngagement(promise: promise) { mp in
        promise.resolve(mp.attributes())
      }
    }

    AsyncFunction("setAttribute") { (key: String, value: String, promise: Promise) in
      SFMCSdk.identity.edit { model in
        model.addAttribute(key: key, value: value)
        return model
      }
      
      self.withEngagement(promise: promise) { mp in
        promise.resolve(mp.attributes())
      }
    }

    AsyncFunction("clearAttribute") { (key: String, promise: Promise) in
      SFMCSdk.identity.edit { model in
        model.clearAttribute(key: key)
        return model
      }
      
      self.withEngagement(promise: promise) { mp in
        promise.resolve(mp.attributes())
      }
    }

    AsyncFunction("addTag") { (tag: String, promise: Promise) in
      self.withEngagement(promise: promise) { mp in
        promise.resolve(mp.addTag(tag))
      }
    }

    AsyncFunction("removeTag") { (tag: String, promise: Promise) in
      self.withEngagement(promise: promise) { mp in
        promise.resolve(mp.removeTag(tag))
      }
    }

    AsyncFunction("getTags") { (promise: Promise) in
      self.withEngagement(promise: promise) { mp in
        promise.resolve(Array(mp.tags() ?? []))
      }
    }

    AsyncFunction("setContactKey") { (contactKey: String, promise: Promise) in
      SFMCSdk.identity.edit { model in
        model.profileId = contactKey
        return model
      }
      
      self.withEngagement(promise: promise) { mp in
        promise.resolve(mp.contactKey())
      }
    }

    AsyncFunction("getContactKey") { (promise: Promise) in
      self.withEngagement(promise: promise) { mp in
        promise.resolve(mp.contactKey())
      }
    }

    AsyncFunction("getSdkState") { (promise: Promise) in
      promise.resolve(SFMCSdk.state())
    }

    AsyncFunction("track") { (name: String, attributes: Dictionary<String, Any>, promise: Promise) in
      let event = CustomEvent(name: name, attributes: attributes)!
      SFMCSdk.track(event: event)
      promise.resolve(true)
    }

    AsyncFunction("deleteMessage") { (messageId: String, promise: Promise) in
      self.withInboxFeature(promise: promise) { inbox in
        _ = inbox.markMessageDeleted(id: messageId)
        promise.resolve(nil)
      }
    }

    AsyncFunction("getDeletedMessageCount") { (promise: Promise) in
      self.withInboxFeature(promise: promise) { inbox in
        promise.resolve(inbox.getDeletedMessagesCount())
      }
    }

    AsyncFunction("getDeletedMessages") { (promise: Promise) in
      self.withInboxFeature(promise: promise) { inbox in
        promise.resolve(self.messagesToJSValue(messages: inbox.getDeletedMessages()))
      }
    }

    AsyncFunction("getMessageCount") { (promise: Promise) in
      self.withInboxFeature(promise: promise) { inbox in
        promise.resolve(inbox.getAllMessagesCount())
      }
    }

    AsyncFunction("getMessages") { (promise: Promise) in
      self.withInboxFeature(promise: promise) { inbox in
        promise.resolve(self.messagesToJSValue(messages: inbox.getAllMessages()))
      }
    }

    AsyncFunction("getReadMessageCount") { (promise: Promise) in
      self.withInboxFeature(promise: promise) { inbox in
        promise.resolve(inbox.getReadMessagesCount())
      }
    }

    AsyncFunction("getReadMessages") { (promise: Promise) in
      self.withInboxFeature(promise: promise) { inbox in
        promise.resolve(self.messagesToJSValue(messages: inbox.getReadMessages()))
      }
    }

    AsyncFunction("getUnreadMessageCount") { (promise: Promise) in
      self.withInboxFeature(promise: promise) { inbox in
        promise.resolve(inbox.getUnreadMessagesCount())
      }
    }

    AsyncFunction("getUnreadMessages") { (promise: Promise) in
      self.withInboxFeature(promise: promise) { inbox in
        promise.resolve(self.messagesToJSValue(messages: inbox.getUnreadMessages()))
      }
    }

    AsyncFunction("markAllMessagesDeleted") { (promise: Promise) in
      self.withInboxFeature(promise: promise) { inbox in
        _ = inbox.markAllMessagesDeleted()
        promise.resolve(nil)
      }
    }

    AsyncFunction("markAllMessagesRead") { (promise: Promise) in
      self.withInboxFeature(promise: promise) { inbox in
        _ = inbox.markAllMessagesRead()
        promise.resolve(nil)
      }
    }

    AsyncFunction("refreshInbox") { (promise: Promise) in
      self.withInboxFeature(promise: promise) { inbox in
        inbox.refreshMessages { successful, _ in
          promise.resolve(successful)
        }
      }
    }

    AsyncFunction("setMessageRead") { (messageId: String, promise: Promise) in
      self.withInboxFeature(promise: promise) { inbox in
        _ = inbox.markMessageRead(id: messageId)
        promise.resolve(nil)
      }
    }
    
    AsyncFunction("trackMessageOpened") { (messageId: String, promise: Promise) in
      self.withInboxFeature(promise: promise) { inbox in
        let message = inbox.getAllMessages().first { $0.messageId == messageId }
        if let message {
          inbox.trackMessageOpenEvent(message)
        }
        promise.resolve(message != nil)
      }
    }

    AsyncFunction("isAnalyticsEnabled") { (promise: Promise) in
      self.withEngagement(promise: promise) { mp in
        promise.resolve(mp.isAnalyticsEnabled())
      }
    }

    AsyncFunction("enableAnalytics") { (promise: Promise) in
      self.withEngagement(promise: promise) { mp in
        mp.setAnalyticsEnabled(true)
        promise.resolve(mp.isAnalyticsEnabled())
      }
    }

    AsyncFunction("disableAnalytics") { (promise: Promise) in
      self.withEngagement(promise: promise) { mp in
        mp.setAnalyticsEnabled(false)
        promise.resolve(mp.isAnalyticsEnabled())
      }
    }

  }
  
  public func inboxMessagesDidChange(_ messages: [InboxMessage], source: MessageProducer) {
    sendEvent("onInboxResponse", [
      "messages": messagesToJSValue(messages: messages)
    ])
  }
  
  internal func onLog(level: LogLevel, subsystem: String, category: LoggerCategory, message: String) {
    sendEvent("onLog", [
      "level": level.rawValue,
      "subsystem": subsystem,
      "category": category.rawValue,
      "message": message
    ])
  }
  
  private func withEngagement(promise: Promise? = nil, _ callback: @escaping (MarketingCloudSdkInterface) -> Void) {
    MarketingCloudSdk.requestSdk { sdk in
      guard let sdk else {
        if let promise {
          promise.reject("ERR_SFMC_SDK_INIT", "Marketing Cloud SDK is unavailable")
        } else {
          log.warn("[expo-marketingcloudsdk] Marketing Cloud SDK is unavailable.")
        }
        return
      }
      callback(sdk)
    }
  }

  private func withPushFeature(promise: Promise, _ callback: @escaping (PushFeatureApi) -> Void) {
    PushFeature.requestSdk { sdk in
      guard let sdk else {
        promise.reject("ERR_SFMC_SDK_INIT", "Marketing Cloud Push Feature is unavailable")
        return
      }
      callback(sdk)
    }
  }

  private func withInboxFeature(promise: Promise, _ callback: @escaping (InboxFeatureApi) -> Void) {
    InboxFeature.requestSdk { inbox in
      guard let inbox else {
        promise.reject("ERR_SFMC_SDK_INIT", "Marketing Cloud Inbox feature is unavailable")
        return
      }
      callback(inbox)
    }
  }

  private func messagesToJSValue(messages: [InboxMessage]) -> [[String: Any?]] {
    let dateFormatter = ISO8601DateFormatter()

    return messages.map { message in
      let notification = message.notificationMessage
      let messageType: Int?
      switch message.messageType {
      case .legacy: messageType = 1
      case .advanced: messageType = 2
      case .pcti: messageType = 3
      @unknown default: messageType = nil
      }

      return [
        "alert": notification?["alert"],
        "custom": customToJSValue(message.custom),
        "customKeys": message.customKeys ?? [:],
        "deleted": message.deleted,
        "endDateUtc": message.endDate.map { dateFormatter.string(from: $0) },
        "id": message.messageId,
        "inboxMessage": message.message?.text,
        "inboxMessageType": messageType,
        "inboxSubtitle": message.subtitle?.text,
        "media": message.media.map { ["url": $0.url, "altText": $0.altText] },
        "read": message.read,
        "sendDateUtc": message.sendDate.map { dateFormatter.string(from: $0) },
        "sound": message.sound,
        "startDateUtc": message.startDate.map { dateFormatter.string(from: $0) },
        "subject": message.subject?.text,
        "subtitle": notification?["subtitle"],
        "title": notification?["title"],
        "url": message.action.value,
      ]
    }
  }

  private func customToJSValue(_ custom: String?) -> [String: Any]? {
    guard let custom else { return nil }
    guard
      let data = custom.data(using: .utf8),
      let value = try? JSONSerialization.jsonObject(with: data),
      let dictionary = value as? [String: Any]
    else {
      log.warn("[expo-marketingcloudsdk] An Inbox message contained custom data that wasn't a JSON object.")
      return nil
    }
    return dictionary
  }
}
