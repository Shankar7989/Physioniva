import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import test from 'node:test';
import vm from 'node:vm';

const source = await readFile(new URL('../app/src/main/assets/local-data-sdk.js', import.meta.url), 'utf8');

function makeSdk(seed = null) {
  const storage = new Map(seed === null ? [] : [['physioniva.records.v1', JSON.stringify(seed)]]);
  const localStorage = {
    getItem(key) {
      return storage.has(key) ? storage.get(key) : null;
    },
    setItem(key, value) {
      storage.set(key, value);
    }
  };
  const context = {
    window: {},
    localStorage,
    globalThis: { crypto: { randomUUID: () => `id-${Math.random()}` } },
    queueMicrotask,
    console
  };
  vm.runInNewContext(source, context);
  return { sdk: context.window.dataSdk, storage };
}

test('local records can be created, updated, deleted, and restored', async () => {
  const first = makeSdk();
  const snapshots = [];
  assert.equal((await first.sdk.init({ onDataChanged: (items) => snapshots.push(items) })).isOk, true);

  assert.equal((await first.sdk.create({ record_type: 'physio', name: 'Dr. Example' })).isOk, true);
  const created = JSON.parse(first.storage.get('physioniva.records.v1'))[0];
  assert.equal(created.name, 'Dr. Example');
  assert.ok(created._localId);

  assert.equal((await first.sdk.update({ ...created, name: 'Dr. Updated' })).isOk, true);
  const second = makeSdk(JSON.parse(first.storage.get('physioniva.records.v1')));
  const restored = [];
  assert.equal((await second.sdk.init({ onDataChanged: (items) => restored.push(items) })).isOk, true);
  await new Promise((resolve) => setImmediate(resolve));
  assert.equal(restored.at(-1)[0].name, 'Dr. Updated');

  assert.equal((await second.sdk.delete(restored.at(-1)[0])).isOk, true);
  assert.deepEqual(JSON.parse(second.storage.get('physioniva.records.v1')), []);
  assert.ok(snapshots.length >= 2);
});

test('malformed stored data is reported instead of silently replaced', async () => {
  const context = {
    window: {},
    localStorage: { getItem: () => '{not json', setItem() {} },
    globalThis: {},
    queueMicrotask,
    console: { error() {} }
  };
  vm.runInNewContext(source, context);
  assert.equal((await context.window.dataSdk.init({ onDataChanged() {} })).isOk, false);
});

test('storage write failures are reported without changing in-memory records', async () => {
  const context = {
    window: {},
    localStorage: {
      getItem: () => null,
      setItem: () => { throw new Error('Storage quota exceeded.'); }
    },
    globalThis: {},
    queueMicrotask,
    console: { error() {} }
  };
  vm.runInNewContext(source, context);
  assert.equal((await context.window.dataSdk.init({ onDataChanged() {} })).isOk, true);
  assert.equal((await context.window.dataSdk.create({ record_type: 'physio' })).isOk, false);
});
