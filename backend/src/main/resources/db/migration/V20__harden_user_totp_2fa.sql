-- V20: durcissement 2FA
-- - otp_last_step : anti-rejeu TOTP (pas de 30s déjà consommé)
-- - totp_secret élargi : le secret est désormais chiffré au repos (AES-GCM, préfixe v1:)

ALTER TABLE users ADD COLUMN otp_last_step BIGINT;
ALTER TABLE users ALTER COLUMN totp_secret SET DATA TYPE VARCHAR(255);
