const assert = require('node:assert/strict');
const test = require('node:test');
const { withAndroidConfig } = require('../build/android');

const tag = '@allboatsrise/expo-marketingcloudsdk(maven:dependencies)';
const oldBlock = (version) => `// @generated begin ${tag} - expo prebuild (DO NOT MODIFY) sync-old
    implementation 'com.salesforce.marketingcloud:marketingcloudsdk:${version}'
// @generated end ${tag}`;

async function applyPlugin(contents) {
  const config = withAndroidConfig({ mods: { android: {} } }, {});
  const result = await config.mods.android.appBuildGradle({
    modResults: { language: 'groovy', contents },
    modRequest: { platform: 'android', modName: 'appBuildGradle', projectRoot: process.cwd() },
    mods: config.mods,
  });
  return result.modResults.contents;
}

test('upgrades previously generated Android SDK dependencies without duplicates', async () => {
  const contents = `dependencies {\n${oldBlock('8.2.2')}\n${oldBlock('10.0.0')}\n}`;
  const updated = await applyPlugin(contents);
  assert.equal((updated.match(/implementation 'com\.salesforce\.marketingcloud:marketingcloudsdk:/g) || []).length, 1);
  assert.match(updated, /marketingcloudsdk:12\.0\.0/);
  assert.doesNotMatch(updated, /marketingcloudsdk:8\.2\.2/);
  assert.doesNotMatch(updated, /marketingcloudsdk:10\.0\.0/);
  assert.doesNotMatch(updated, /marketingcloudsdk:11\.1\.0/);
  assert.equal(await applyPlugin(updated), updated);
});

test('adds the Android SDK dependency to a fresh project', async () => {
  const updated = await applyPlugin('dependencies {\n    implementation "example:library:1.0"\n}');
  assert.match(updated, /marketingcloudsdk:12\.0\.0/);
  assert.match(updated, /implementation "example:library:1\.0"/);
  assert.equal(await applyPlugin(updated), updated);
});
