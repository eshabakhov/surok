const assert = require('node:assert/strict');
const fs = require('node:fs');
const { test } = require('node:test');
const vm = require('node:vm');

test('switching roster sections keeps the login and page size and opens the first page', () => {
    const handlers = new Map();
    const document = {};
    const window = { location: { pathname: '/schools/7/users', search: '?role=TEACHER&offset=4&limit=5' } };
    const $ = selector => {
        if (typeof selector === 'function') { return selector(); }
        if (selector === document) {
            return { on: (event, target, callback) => handlers.set(target, callback) };
        }
        return { val: () => ' Лена & Аня ' };
    };
    const script = ['shared/query.js', 'school/roster.js'].map(file =>
        fs.readFileSync('src/main/resources/static/js/' + file, 'utf8')
            .replace(/^import .*;\r?\n/gm, '').replace(/^export const /gm, 'const ')).join('\n');
    vm.runInNewContext(script, { $, collection: () => {}, document, window, URLSearchParams });
    const link = { dataset: { rosterRole: 'STUDENT' } };
    handlers.get('[data-roster-role]').call(link);
    const url = new URL(link.href, 'https://school.test');
    assert.deepEqual([url.pathname, Object.fromEntries(url.searchParams)], [
        '/schools/7/users', { role: 'STUDENT', offset: '1', limit: '5', filter: 'name:Лена & Аня' }
    ]);
    link.dataset.rosterRole = '';
    handlers.get('[data-roster-role]').call(link);
    assert.equal(new URL(link.href, 'https://school.test').searchParams.has('role'), false);
});
