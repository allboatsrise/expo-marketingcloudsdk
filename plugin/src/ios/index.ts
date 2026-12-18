import {
  ConfigPlugin,
  withPodfile,
  withInfoPlist,
} from '@expo/config-plugins';

import { MarketingCloudSdkPluginValidProps } from '../types';

export const withIOSConfig: ConfigPlugin<MarketingCloudSdkPluginValidProps> = (
  config,
  props
) => {
  config = withSalesforcePodSources(config)
  config = withInfo(config, props)
  config = withRemoteNotificationsBackgroundMode(config, props)

  return config;
};

const withSalesforcePodSources: ConfigPlugin = (config) =>
  withPodfile(config, (config) => {
    const sources = [
      "source 'https://github.com/salesforce-marketingcloud/cocoapods-specs.git'",
      "source 'https://cdn.cocoapods.org/'",
    ];
    const lines = config.modResults.contents.split('\n');
    if (!lines.includes(sources[0])) {
      const cdnIndex = lines.indexOf(sources[1]);
      const firstSourceIndex = lines.findIndex((line) => /^\s*source\s+/.test(line));
      const insertIndex = cdnIndex >= 0 ? cdnIndex : firstSourceIndex >= 0 ? firstSourceIndex : 0;
      lines.splice(insertIndex, 0, sources[0]);
    }
    if (!lines.includes(sources[1])) {
      const salesforceIndex = lines.indexOf(sources[0]);
      const firstSourceIndex = lines.findIndex((line) => /^\s*source\s+/.test(line));
      const insertIndex = salesforceIndex >= 0 ? salesforceIndex + 1 : firstSourceIndex >= 0 ? firstSourceIndex : 0;
      lines.splice(insertIndex, 0, sources[1]);
    }
    config.modResults.contents = lines.join('\n');
    return config;
  });

const withInfo: ConfigPlugin<MarketingCloudSdkPluginValidProps> = (config, props) => {
  return withInfoPlist(config, (config) => {
    config.modResults.SFMCDebug = props.debug
    config.modResults.SFMCAccessToken = props.accessToken
    config.modResults.SFMCAnalyticsEnabled = props.analyticsEnabled
    config.modResults.SFMCApplicationId = props.appId
    config.modResults.SFMCApplicationControlsBadging = props.applicationControlsBadging
    config.modResults.SFMCDelayRegistrationUntilContactKeyIsSet = props.delayRegistrationUntilContactKeyIsSet
    config.modResults.SFMCInboxEnabled = props.inboxEnabled
    config.modResults.SFMCLocationEnabled = props.locationEnabled
    config.modResults.SFMCMid = props.mid ?? ''
    config.modResults.SFMCServerUrl = props.serverUrl
    config.modResults.SFMCMarkNotificationReadOnInboxNotificationOpen = props.markNotificationReadOnInboxNotificationOpen
    return config
  })
}

const withRemoteNotificationsBackgroundMode: ConfigPlugin<MarketingCloudSdkPluginValidProps> = (config, props) => {
  config = withInfoPlist(config, (config) => {
    if (!Array.isArray(config.modResults.UIBackgroundModes)) {
      config.modResults.UIBackgroundModes = [];
    }
    if (!config.modResults.UIBackgroundModes.includes('remote-notification')) {
      config.modResults.UIBackgroundModes.push('remote-notification');
    }
    return config;
  });

  return config;
}
