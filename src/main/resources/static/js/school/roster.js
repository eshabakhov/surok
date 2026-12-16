import { collection } from '../shared/collection.js';
import { query } from '../shared/query.js';

$(() => {
    collection({
        search: '#roster-search',
        results: '#roster-results',
        pagination: '#roster-pagination',
        accept: 'text/vnd.surok.school-users-fragment+html'
    });
    $(document).on('click auxclick', '[data-roster-role]', function () {
        const search = $('#roster-search').val().trim();
        const current = query(window.location.search);
        const role = this.dataset.rosterRole;
        const next = current.replaced('role', role ? [role] : [])
            .replaced('filter', search ? [`name:${search}`] : [])
            .paged(1, current.parameter('limit', '15'));
        this.href = `${window.location.pathname}?${next.text()}`;
    });
});
