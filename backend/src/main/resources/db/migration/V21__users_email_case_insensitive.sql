-- Un email ne désigne qu'un compte : on stocke toujours la forme en minuscules.
-- La recherche (login, invitation, reset) ignore déjà la casse.
UPDATE users
SET email = lower(email)
WHERE email <> lower(email);
