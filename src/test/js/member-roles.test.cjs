const assert = require('node:assert/strict');
const fs = require('node:fs');
const { test } = require('node:test');
const vm = require('node:vm');

test('profile buttons grant a school role and revoke only the selected assignment', () => {
    const source = fs.readFileSync('src/main/resources/static/js/school/member-roles.js', 'utf8');
    const requests = [];
    let click;
    let reloads = 0;
    const $ = target => typeof target === 'function' ? target() : {
        on(event, handler) { click = handler; }
    };
    $.ajax = options => {
        requests.push(options);
        return { done(callback) { callback(); return this; }, fail() {} };
    };
    vm.runInNewContext(source, { $, window: { location: { reload() { reloads += 1; } } } });
    const roles = '/schools/3/users/17/roles';
    click.call({ dataset: { grant: roles, role: 'TEACHER' } });
    click.call({ dataset: { revoke: roles + '/42' } });
    const media = 'application/vnd.surok.school-role.v1+json';
    assert.deepEqual(JSON.parse(JSON.stringify(requests)), [
        { url: roles, method: 'POST', contentType: media, headers: { Accept: media }, data: '{"role":"TEACHER"}' },
        { url: roles + '/42', method: 'DELETE' }
    ]);
    assert.equal(reloads, 2);
});
