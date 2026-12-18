const assert = require('node:assert/strict');
const test = require('node:test');
const { withIOSConfig } = require('../build/ios');

async function applyPlugin(contents) {
  const config = withIOSConfig({ mods: { ios: {} } }, {});
  const result = await config.mods.ios.podfile({
    modResults: { language: 'ruby', contents },
    modRequest: { platform: 'ios', modName: 'podfile', projectRoot: process.cwd() },
    mods: config.mods,
  });
  return result.modResults.contents;
}

test('adds Salesforce CocoaPods sources to a fresh Podfile', async () => {
  const updated = await applyPlugin("platform :ios, '15.1'\n");
  assert.match(updated, /source 'https:\/\/github\.com\/salesforce-marketingcloud\/cocoapods-specs\.git'/);
  assert.match(updated, /source 'https:\/\/cdn\.cocoapods\.org\/'/);
  assert.ok(updated.indexOf('cocoapods-specs.git') < updated.indexOf('cdn.cocoapods.org'));
  assert.equal(await applyPlugin(updated), updated);
});

test('preserves and completes existing CocoaPods source declarations', async () => {
  const contents = "source 'https://cdn.cocoapods.org/'\nplatform :ios, '15.1'\n";
  const updated = await applyPlugin(contents);
  assert.equal((updated.match(/source 'https:\/\/cdn\.cocoapods\.org\/'/g) || []).length, 1);
  assert.match(updated, /source 'https:\/\/github\.com\/salesforce-marketingcloud\/cocoapods-specs\.git'/);
  assert.ok(updated.indexOf('cocoapods-specs.git') < updated.indexOf('cdn.cocoapods.org'));
});
