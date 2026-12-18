import { ConfigPlugin, AndroidConfig, withStringsXml, withProjectBuildGradle, withAppBuildGradle} from '@expo/config-plugins';
import { mergeContents, removeGeneratedContents } from '@expo/config-plugins/build/utils/generateCode';
import { MarketingCloudSdkPluginValidProps } from '../types';

export const withAndroidConfig: ConfigPlugin<MarketingCloudSdkPluginValidProps> = (config, props) => {
  // Add Marketing Cloud SDK repository
  config = withConfigureRepository(config, props)

  // Set configuration on resources
  config = withConfiguration(config, props)

  return config;
};

const withConfigureRepository: ConfigPlugin<MarketingCloudSdkPluginValidProps> = (config) => {
  config = withProjectBuildGradle(config, async config => {
    config.modResults.contents = mergeContents({
      src: config.modResults.contents,
      newSrc: `        maven { url 'https://salesforce-marketingcloud.github.io/MarketingCloudSDK-Android/repository' }`,
      anchor: 'allprojects {',
      offset: 2,
      tag: '@allboatsrise/expo-marketingcloudsdk(maven:repositories)',
      comment: '//'
    }).contents
    
    return config
  })

  return withAppBuildGradle(config, async config => {
    const tag = '@allboatsrise/expo-marketingcloudsdk(maven:dependencies)';
    const escapedTag = tag.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
    let contents = config.modResults.contents;
    let previousContents = removeGeneratedContents(contents, escapedTag);
    while (previousContents !== null) {
      contents = previousContents;
      previousContents = removeGeneratedContents(contents, escapedTag);
    }

    config.modResults.contents = mergeContents({
      src: contents,
      newSrc: `    implementation 'com.salesforce.marketingcloud:marketingcloudsdk:12.0.0'`,
      anchor: /dependencies\s?{/,
      offset: 1,
      tag,
      comment: '//'
    }).contents
    
    return config
  })
}

const withConfiguration: ConfigPlugin<MarketingCloudSdkPluginValidProps> = (config, props) => {
    return withStringsXml(config, config => {
      // Helper to add string.xml JSON items or overwrite existing items with the same name.
      config.modResults = AndroidConfig.Strings.setStringItem(
        [
          // XML represented as JSON
          { $: { name: 'expo_marketingcloudsdk_debug', translatable: 'false' }, _: props.debug ? 'true' : 'false' },
          { $: { name: 'expo_marketingcloudsdk_app_id', translatable: 'false' }, _: props.appId },
          { $: { name: 'expo_marketingcloudsdk_mid', translatable: 'false' }, _: props.mid ?? '' },
          { $: { name: 'expo_marketingcloudsdk_access_token', translatable: 'false' }, _: props.accessToken },
          { $: { name: 'expo_marketingcloudsdk_server_url', translatable: 'false' }, _: props.serverUrl },
          { $: { name: 'expo_marketingcloudsdk_sender_id', translatable: 'false' }, _: props.senderId ?? '' },
          { $: { name: 'expo_marketingcloudsdk_analytics_enabled', translatable: 'false' }, _: props.analyticsEnabled ? 'true' : 'false' },
          { $: { name: 'expo_marketingcloudsdk_delay_registration_until_contact_key_is_set', translatable: 'false' }, _: props.delayRegistrationUntilContactKeyIsSet ? 'true' : 'false' },
          { $: { name: 'expo_marketingcloudsdk_inbox_enabled', translatable: 'false' }, _: props.inboxEnabled ? 'true' : 'false' },
          { $: { name: 'expo_marketingcloudsdk_mark_message_read_on_inbox_notification_open', translatable: 'false' }, _: props.markNotificationReadOnInboxNotificationOpen ? 'true' : 'false' },
        ],
        config.modResults
      );
    
    return config;
  });
}
