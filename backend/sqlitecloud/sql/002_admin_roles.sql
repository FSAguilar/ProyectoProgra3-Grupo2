-- Administrative SQL only. Never expose this as an unauthenticated Edge Function.
UPDATE usuarios
SET rol = :rol
WHERE id = :firebase_uid
  AND :rol IN ('USUARIO', 'REVISOR', 'ADMINISTRADOR');

-- Revoke elevated permissions: UPDATE usuarios SET rol='USUARIO' WHERE id=:firebase_uid;
