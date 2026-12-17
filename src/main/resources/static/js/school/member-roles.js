$(() => {
    $('[data-grant], [data-revoke]').on('click', function () {
        const { grant, revoke, role } = this.dataset;
        this.disabled = true;
        const media = 'application/vnd.surok.school-role.v1+json';
        $.ajax(grant ? {
            url: grant,
            method: 'POST',
            contentType: media,
            headers: { Accept: media },
            data: JSON.stringify({ role })
        } : { url: revoke, method: 'DELETE' }).done(() => window.location.reload()).fail(() => {
            $('#role-error').text('Не удалось изменить роль в школе.').prop('hidden', false);
            this.disabled = false;
        });
    });
});
