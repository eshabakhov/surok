UPDATE public.web_session AS session
SET expires_at = CASE WHEN account.deleted IS NULL
    THEN GREATEST(session.expires_at, CURRENT_TIMESTAMP + ? * INTERVAL '1 second')
    ELSE CURRENT_TIMESTAMP END
FROM public."user" AS account
WHERE session.token_hash = ? AND session.expires_at > CURRENT_TIMESTAMP
    AND account.id = session.user_id
RETURNING CASE WHEN account.deleted IS NULL THEN session.user_id END
