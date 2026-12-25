const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const ts = require(process.env.TYPESCRIPT_PATH || '/Applications/DevEco-Studio.app/Contents/tools/ohpm/node_modules/typescript');
const source = fs.readFileSync(__dirname + '/../location-native/src/main/ets/LocationClient.ets', 'utf8');
let granted = true, enabled = true, listener, removes = 0, systemCache, cacheError = 3301200, cacheReads = 0;
const geoLocationManager = {
  LocationRequestPriority: { ACCURACY: 1 }, isLocationEnabled: () => enabled,
  getLastLocation: () => {
    cacheReads++;
    if (!systemCache) throw Object.assign(new Error('No cached location'), {code: cacheError});
    return systemCache;
  },
  on: (_, options, callback) => { listener = callback; },
  off: (_, callback) => { assert.equal(callback, listener); removes++; },
};
const moduleExports = {};
vm.runInNewContext(ts.transpileModule(source, {compilerOptions: {module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2020}}).outputText,
  {exports: moduleExports, require: (name) => name === '@kit.LocationKit' ? {geoLocationManager} : {
    bundleManager: { BundleFlag: { GET_BUNDLE_INFO_WITH_APPLICATION: 1 }, getBundleInfoForSelfSync: flag => {
      assert.equal(flag, 1);
      return { appInfo: { accessTokenId: 123 } };
    }},
    abilityAccessCtrl: { createAtManager: () => ({ checkAccessTokenSync: (token, name) => {
      assert.equal(token, 123);
      assert.equal(name, 'ohos.permission.APPROXIMATELY_LOCATION');
      return granted ? 0 : -1;
    }}), GrantStatus: { PERMISSION_GRANTED: 0 }}
  }, setTimeout, clearTimeout, Date, Number, Error});
(async () => {
  const {LocationClient, LocationOptions} = moduleExports;
  granted = false;
  assert.equal((await new LocationClient().currentLocation().result).status, 'permission_missing');
  granted = true; enabled = false;
  assert.equal((await new LocationClient().currentLocation().result).status, 'service_disabled');
  enabled = true;
  const now = Date.now();
  systemCache = {latitude: 30, longitude: 120, accuracy: 1500, timeStamp: now};
  const cachedClient = new LocationClient();
  const fromSystem = await cachedClient.currentLocation().result;
  assert.equal(fromSystem.status, 'available');
  assert.equal(fromSystem.fix.accuracyMeters, 1500, 'cache preserves lower-accuracy coordinates');
  assert.equal(fromSystem.fix.timestampMillis, now);
  assert.equal((await cachedClient.currentLocation().result).fix.accuracyMeters, 1500);
  assert.equal(cacheReads, 1, 'a new client reads the system cache after permission/service checks');
  assert.equal(listener, undefined, 'acceptable system cache does not start a listener');
  for (const fix of [
    {...systemCache, timeStamp: now - 400000}, {...systemCache, timeStamp: now + 10000},
    {...systemCache, timeStamp: -1}, {...systemCache, timeStamp: NaN}, {...systemCache, timeStamp: Infinity},
    {...systemCache, longitude: 181},
  ]) {
    systemCache = fix;
    const waiting = new LocationClient().currentLocation(), late = listener;
    waiting.cancel();
    late({latitude: 30, longitude: 120, accuracy: 1, timeStamp: Date.now()});
    assert.equal((await waiting.result).status, 'cancelled', 'rejected system cache keeps cancellable live lookup');
  }
  systemCache = undefined; removes = 0;
  for (const [code, status] of [[201, 'permission_missing'], [3301100, 'service_disabled']]) {
    cacheError = code;
    assert.equal((await new LocationClient().currentLocation().result).status, status);
  }
  cacheError = 3301200;
  const client = new LocationClient();
  const cancelled = client.currentLocation(); cancelled.cancel(); cancelled.cancel();
  assert.equal((await cancelled.result).status, 'cancelled'); assert.equal(removes, 1);
  const options = new LocationOptions(); options.timeoutMillis = 10;
  assert.equal((await client.currentLocation(options).result).status, 'timed_out'); assert.equal(removes, 2);
  const pending = client.currentLocation();
  listener({latitude: 91, longitude: 120, accuracy: 20, timeStamp: now});
  assert.equal(removes, 2);
  listener({latitude: 30, longitude: 120, accuracy: NaN, timeStamp: now + 10000});
  const live = await pending.result;
  assert.equal(live.status, 'available');
  assert.equal(live.fix.accuracyMeters, NaN);
  assert.equal(live.fix.timestampMillis, now + 10000);
  assert.equal(removes, 3);
  const afterFuture = client.currentLocation();
  afterFuture.cancel();
  assert.equal((await afterFuture.result).status, 'cancelled', 'the same future fix cannot be reused as cache');
  const freshOptions = new LocationOptions(); freshOptions.maxAgeMillis = 1000;
  systemCache = {latitude: 30, longitude: 120, accuracy: 20, timeStamp: Date.now() - 3644};
  const freshClient = new LocationClient();
  const fresh = freshClient.currentLocation(freshOptions);
  listener({latitude: 30, longitude: 120, accuracy: 20, timeStamp: Date.now() - 3644});
  assert.equal((await fresh.result).status, 'available', 'new callback is not limited by cache age');
  const again = freshClient.currentLocation(freshOptions);
  again.cancel();
  assert.equal((await again.result).status, 'cancelled', 'old instance and system caches are not reused');
  systemCache = {latitude: 30, longitude: 120, accuracy: 20, timeStamp: Date.now()};
  const readsBefore = cacheReads;
  const zeroAge = new LocationOptions(); zeroAge.maxAgeMillis = 0;
  const legacyNoCache = new LocationOptions(); legacyNoCache.useCachedLocation = false;
  for (const uncached of [zeroAge, legacyNoCache]) {
    const priorListener = listener;
    const request = cachedClient.currentLocation(uncached);
    assert.notEqual(listener, priorListener, 'uncached requests install a new listener even with a warm instance cache');
    listener({latitude: 30, longitude: 120, accuracy: 20, timeStamp: now});
    assert.equal((await request.result).status, 'available');
  }
  assert.equal(cacheReads, readsBefore, 'uncached requests each listen without reading system cache');
  systemCache = undefined;
  const isolated = new LocationClient();
  const old = isolated.currentLocation(), oldListener = listener;
  old.cancel();
  oldListener({latitude: 30, longitude: 120, accuracy: 1, timeStamp: Date.now()});
  assert.equal((await old.result).status, 'cancelled');
  const replacement = isolated.currentLocation();
  assert.notEqual(listener, oldListener, 'cancelled read cannot populate cache for successor');
  oldListener({latitude: 30, longitude: 120, accuracy: 1, timeStamp: Date.now()});
  const beforeReplacement = removes;
  listener({latitude: Infinity, longitude: 120, accuracy: 1, timeStamp: Date.now()});
  listener({latitude: 30, longitude: NaN, accuracy: 1, timeStamp: Date.now()});
  assert.equal(removes, beforeReplacement);
  replacement.cancel();
  assert.equal((await replacement.result).status, 'cancelled');
  for (const [field, value] of [['timeoutMillis', 0], ['timeoutMillis', 2147483648],
    ['timeoutMillis', 1.5], ['maxAgeMillis', -1], ['maxAgeMillis', NaN],
    ['maxAccuracyMeters', -1], ['maxAccuracyMeters', Infinity], ['useCachedLocation', 'false']]) {
    const bad = new LocationOptions(); bad[field] = value;
    assert.throws(() => client.currentLocation(bad), /Invalid location options/);
  }
  const ancientOptions = new LocationOptions(); ancientOptions.maxAgeMillis = Number.MAX_SAFE_INTEGER;
  const ancientClient = new LocationClient();
  const ancient = ancientClient.currentLocation(ancientOptions);
  listener({latitude: 30, longitude: 120, accuracy: -1, timeStamp: -1});
  assert.equal((await ancient.result).fix.timestampMillis, -1, 'live fixes preserve a negative system timestamp');
  const afterAncient = ancientClient.currentLocation(ancientOptions);
  afterAncient.cancel();
  assert.equal((await afterAncient.result).status, 'cancelled', 'negative timestamps cannot be reused with a large cache budget');
  const revoked = new LocationClient().currentLocation(options);
  granted = false;
  assert.equal((await revoked.result).status, 'permission_missing', 'timeout rechecks revoked permission');
  granted = true;
  const switchedOff = new LocationClient().currentLocation(options);
  enabled = false;
  assert.equal((await switchedOff.result).status, 'service_disabled', 'timeout rechecks system service');
  enabled = true;
  console.log('location HAR contract checks passed');
})().catch(error => { console.error(error); process.exitCode = 1; });
