import { delayed } from '../shared/delayed.js';

$(() => {
    const input = document.querySelector('#roster-search-login');
    const error = $('#enrollment-error');
    let revision = 0;
    let pending;
    const message = text => error.text(text).prop('hidden', !text);
    const lookup = async version => {
        if (version !== revision || !input.value.trim()) {
            return;
        }
        pending = new window.AbortController();
        const params = new URLSearchParams({ q: input.value.trim(), results: 'true' });
        try {
            const response = await window.fetch(`${input.form.action}?${params}`, { signal: pending.signal });
            const page = new window.DOMParser().parseFromString(await response.text(), 'text/html');
            const rows = page.querySelector('#enrollment-results');
            if (!response.ok || response.redirected || !rows) {
                throw new Error();
            }
            if (version === revision) {
                document.querySelector('#enrollment-results').replaceWith(rows);
            }
        } catch (failure) {
            if (version === revision && failure.name !== 'AbortError') {
                message('Не удалось загрузить результаты поиска.');
            }
        }
    };
    const later = delayed(250, lookup);
    const search = immediate => {
        revision += 1;
        pending?.abort();
        message('');
        $('#enrollment-results').empty();
        if (immediate) {
            lookup(revision);
        } else {
            later(revision);
        }
    };
    $(input).on('input', () => search(false));
    $(input.form).on('submit', event => {
        event.preventDefault();
        search(true);
    });
    $(document).on('submit', '[data-member]', async function (event) {
        event.preventDefault();
        const button = this.querySelector('button');
        button.disabled = true;
        try {
            const response = await window.fetch(this.action, {
                method: 'POST',
                headers: { Accept: 'text/html' },
                body: new URLSearchParams(new window.FormData(this))
            });
            if (!response.ok || new window.URL(response.url).pathname !== this.dataset.member) {
                throw new Error();
            }
            search(true);
        } catch {
            message('Не удалось добавить пользователя в состав.');
            button.disabled = false;
        }
    });
    $(document).on('click', '[data-remove]', function () {
        if (confirm('Исключить пользователя из состава этой школы?')) {
            this.disabled = true;
            $.ajax({ url: this.dataset.remove, method: 'DELETE' }).done((body, status, xhr) => {
                if (xhr.status === 204) {
                    search(true);
                } else {
                    message('Не удалось исключить пользователя из состава.');
                    this.disabled = false;
                }
            }).fail(() => {
                message('Не удалось исключить пользователя из состава.');
                this.disabled = false;
            });
        }
    });
});
