SELECT school_user_role.id, role.name
FROM public.school_user_role
JOIN public.school_user ON school_user.id = school_user_role.school_user_id
JOIN public.role ON role.id = school_user_role.role_id
WHERE school_user.school_id = ? AND school_user.user_id = ?
ORDER BY school_user_role.id
