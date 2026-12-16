const assert = require('node:assert/strict');
const fs = require('node:fs');
const { test } = require('node:test');
const vm = require('node:vm');

test('only the latest live search replaces the enrollment results', async () => {
    const input = { form: { action: '/schools/7/users/create' }, value: '' };
    const queries = [];
    const shown = [];
    const handlers = new Map();
    const results = { replaceWith: rows => shown.push(rows) };
    const document = { querySelector: key => key === '#roster-search-login' ? input : results };
    const $ = target => typeof target === 'function' ? target() : {
        on(event, callback) { handlers.set(target, callback); },
        text() { return this; },
        prop() {},
        empty() {}
    };
    const window = {
        AbortController,
        DOMParser: class { parseFromString(text) { return { querySelector: () => text }; } },
        fetch(url, { signal }) {
            return new Promise(resolve => queries.push({ url, signal, resolve }));
        }
    };
    let scheduled;
    const delayed = (timeout, lookup) => value => { scheduled = () => lookup(value); };
    const source = fs.readFileSync('src/main/resources/static/js/school/enrollment.js', 'utf8');
    vm.runInNewContext(source.replace(/^import .*;$/m, ''), { $, delayed, document, window, URLSearchParams });
    input.value = 'first';
    handlers.get(input)();
    const first = scheduled();
    input.value = 'second';
    handlers.get(input)();
    const second = scheduled();
    queries[1].resolve({ ok: true, text: async () => 'second' });
    await second;
    queries[0].resolve({ ok: true, text: async () => 'first' });
    await first;
    assert.deepEqual([queries[0].signal.aborted, queries[1].url, shown], [
        true, '/schools/7/users/create?q=second&results=true', ['second']
    ]);
});
