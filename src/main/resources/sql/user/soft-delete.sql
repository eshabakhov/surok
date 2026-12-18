WITH removed AS (
    UPDATE public."user" SET deleted = CAST(? AS timestamptz) WHERE id = ? RETURNING id
)
DELETE FROM public.web_session WHERE user_id IN (SELECT id FROM removed)
