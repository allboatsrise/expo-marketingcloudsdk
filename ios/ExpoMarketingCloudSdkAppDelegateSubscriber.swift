import ExpoModulesCore
import ExpoNotifications
import SFMCSDK
import MarketingCloudSDK
import PushFeatureSDK
import InboxFeatureSDK

public class ExpoMarketingCloudSdkAppDelegateSubscriber : ExpoAppDelegateSubscriber {
  private var notificationDelegate: ExpoMarketingCloudSdkNotificationsDelegate?
  
  public func application(_ application: UIApplication, didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey : Any]? = nil) -> Bool {

    let debug = Bundle.main.object(forInfoDictionaryKey: "SFMCDebug") as? Bool ?? false;
    let accessToken = Bundle.main.object(forInfoDictionaryKey: "SFMCAccessToken") as! String
    let analyticsEnabled = Bundle.main.object(forInfoDictionaryKey: "SFMCAnalyticsEnabled") as? Bool ?? false;
    let appId = Bundle.main.object(forInfoDictionaryKey: "SFMCApplicationId") as! String
    let applicationControlsBadging = Bundle.main.object(forInfoDictionaryKey: "SFMCApplicationControlsBadging") as? Bool ?? false;
    let delayRegistrationUntilContactKeyIsSet = Bundle.main.object(forInfoDictionaryKey: "SFMCDelayRegistrationUntilContactKeyIsSet") as? Bool ?? false;
    let inboxEnabled = Bundle.main.object(forInfoDictionaryKey: "SFMCInboxEnabled") as? Bool ?? false;
    let locationEnabled = Bundle.main.object(forInfoDictionaryKey: "SFMCLocationEnabled") as? Bool ?? false;
    let mid = Bundle.main.object(forInfoDictionaryKey: "SFMCMid") as? String;
    let serverUrl = URL(string: Bundle.main.object(forInfoDictionaryKey: "SFMCServerUrl") as! String)!;
    let markMessageReadOnInboxNotificationOpen = Bundle.main.object(forInfoDictionaryKey: "SFMCMarkNotificationReadOnInboxNotificationOpen") as? Bool ?? false;

    if (debug) {
      // Enable logging for debugging early on. Debug level is not recommended for production apps, as significant data
      // about the MobilePush will be logged to the console.
      SFMCSdk.setLogger(logLevel: .debug)
    }
    
    var mobilePushBuilder = MarketingCloudSdkConfigBuilder(appId: appId)
        .setAccessToken(accessToken)
        .setMarketingCloudServerUrl(serverUrl)
        .setLocationEnabled(locationEnabled)
        .setAnalyticsEnabled(analyticsEnabled)
        .setDelayRegistrationUntilContactKeyIsSet(delayRegistrationUntilContactKeyIsSet)
    
    if let mid {
      mobilePushBuilder = mobilePushBuilder.setMid(mid)
    }
    
    let completionHandler: ([ModuleInitStatus]) -> Void = { statuses in
      for status in statuses {
        if status.moduleName == .pushFeature && status.initStatus == .success {
          let delegate = ExpoMarketingCloudSdkNotificationsDelegate()
          self.notificationDelegate = delegate
          NotificationCenterManager.shared.addDelegate(delegate)
        } else if status.moduleName == .inboxFeature && status.initStatus == .success {
          InboxFeature.requestSdk { inbox in
            guard let inbox else {
              log.warn("[expo-marketingcloudsdk] Marketing Cloud Inbox feature is unavailable.")
              return
            }
            inbox.setInboxEnabled(inboxEnabled)
          }
        } else if status.initStatus != .success {
          log.warn("[expo-marketingcloudsdk] Failed to initialize \(status.moduleName.rawValue): \(status.initStatus.rawValue)")
        }
      }
    }
            
    let pushFeatureConfig = PushFeatureConfigBuilder()
      .setApplicationControlsBadging(applicationControlsBadging)
      .build()
    let inboxFeatureConfig = InboxFeatureConfigBuilder()
      .setMarkMessageReadOnInboxNotificationOpen(markMessageReadOnInboxNotificationOpen)
      .setUnreadMessageBadgeEnabled(!applicationControlsBadging)
      .build()
    SFMCSdk.initializeSdk(
      ConfigBuilder()
        .setEngagement(config: mobilePushBuilder.build())
        .setPushFeature(config: pushFeatureConfig)
        .setInboxFeature(config: inboxFeatureConfig)
        .build(),
      completion: completionHandler
    )
    
    return true
  }
}
