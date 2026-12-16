import { collection } from '../shared/collection.js';

$(() => {
    collection({
        search: '#users-search',
        results: '#users-results',
        pagination: '#users-pagination',
        accept: 'text/vnd.surok.users-fragment+html'
    });
});
