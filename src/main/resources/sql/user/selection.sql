WITH matching AS (
    SELECT account.id, account.username,
        coalesce(array_agg(role.name::text ORDER BY role.name)
            FILTER (WHERE role.id IS NOT NULL), ARRAY[]::text[]) AS roles
    FROM public."user" AS account
    LEFT JOIN public.user_role AS assignment ON assignment.user_id = account.id
    LEFT JOIN public.role ON role.id = assignment.role_id
    WHERE account.deleted IS NULL AND strpos(lower(account.username), lower(?)) > 0
    GROUP BY account.id, account.username
    HAVING ? OR bool_or(role.name::text = ANY(?::text[]))
)
SELECT page.id, page.username, page.roles, totals.total
FROM (SELECT count(*) AS total FROM matching) AS totals
LEFT JOIN (
    SELECT * FROM matching ORDER BY username, id LIMIT ? OFFSET ?
) AS page ON true
ORDER BY page.username, page.id
