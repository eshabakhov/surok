SELECT id, username, EXISTS (
    SELECT 1 FROM public.school_user WHERE school_id = ? AND user_id = account.id
) AS enrolled
FROM public."user" AS account
WHERE deleted IS NULL
    AND (strpos(lower(username), lower(?)) > 0 OR lower(email) = lower(?))
ORDER BY (lower(username) = lower(?) OR lower(email) = lower(?)) DESC, username, id
LIMIT 20
