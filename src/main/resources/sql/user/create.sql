INSERT INTO public."user" (username, password, email)
VALUES (?, ?, ?)
RETURNING *
