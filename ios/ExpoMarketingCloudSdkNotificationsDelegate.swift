import ExpoModulesCore
import ExpoNotifications
import SFMCSDK
import MarketingCloudSDK
import PushFeatureSDK

class ExpoMarketingCloudSdkNotificationsDelegate : NSObject, NotificationDelegate {
    public func didReceive(_ userInfo: [AnyHashable : Any], completionHandler: @escaping (UIBackgroundFetchResult) -> Void) -> Bool {
        PushFeature.requestSdk { push in
          guard let push else {
            log.warn("[expo-marketingcloudsdk] Push feature is unavailable.")
            return
          }
          push.setNotificationUserInfo(userInfo)
        }
        completionHandler(UIBackgroundFetchResult.newData)
        return true
    }
    
    public func didReceive(_ response: UNNotificationResponse, completionHandler: @escaping () -> Void) -> Bool {
        PushFeature.requestSdk { push in
          guard let push else {
            log.warn("[expo-marketingcloudsdk] Push feature is unavailable.")
            return
          }
          push.setNotificationResponse(response)
        }
        return false
    }
}
