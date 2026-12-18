WITH retired AS (
    DELETE FROM public.web_session WHERE token_hash = ? OR expires_at <= CURRENT_TIMESTAMP
), attempt AS (
    INSERT INTO public.login_attempt (user_id, time, success)
    SELECT ?, CURRENT_TIMESTAMP, true WHERE ?
)
INSERT INTO public.web_session (token_hash, user_id, expires_at)
VALUES (?, ?, CURRENT_TIMESTAMP + ? * INTERVAL '1 second')
