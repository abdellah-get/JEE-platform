# Étude — P13 (audit complet plateforme, multi-utilisateurs & sécurité)

**Date :** 2026-11-30  
**Contexte :** P0–P12 livrés. Audit complet multi-agents + tests live (Maven 50/50, Playwright 13/13, stress concurrence & sécurité sur API et Chromium).  
**Board :** [JEE Platform — Missions](https://github.com/users/abdellah-get/projects/6)

---

## 1. Priorisation

1. **Urgences session & brute-force (`#176`, `#177`)** — rate-limit 2FA/IP, concurrence refresh multi-onglets, dispatch `ASYNC`/`ERROR`, atomicité codes de secours & anti-rejeu TOTP.
2. **RBAC & concurrence métier (`#178`, `#181`)** — isolation `ADMIN_TECH`, révocation immédiate à la désactivation, IDOR CRM, collisions PK / `StaleStateException` sur RSVP / membres / budgets / notes de frais.
3. **Transactions, scalabilité & qualité prod (`#179`, `#182`, `#180`)** — I/O SMTP/S3 hors transactions, cleanup blobs, bugs Dashboard/Finance, N+1 + PostgreSQL, upgrade Next.js, lint, CSP & correctifs UI.

---

## 2. Missions GitHub (P13)

| # | Titre | Périmètre | Statut |
|---|-------|-----------|--------|
| [176](https://github.com/abdellah-get/JEE-platform/issues/176) | Rate-limit 2FA/IP, concurrence `/auth/refresh` multi-onglets & `SecurityConfig` `ASYNC`/`ERROR` | Sécurité · Back · Front | **Implémenté (local)** |
| [177](https://github.com/abdellah-get/JEE-platform/issues/177) | Durcissement 2FA (anti double-spend codes secours, anti-rejeu TOTP, chiffrement secret & `DELETE` format) | Sécurité · Back | À faire |
| [178](https://github.com/abdellah-get/JEE-platform/issues/178) | RBAC strict `ADMIN_TECH`, révocation session/SSE & garde-fous CRM / Projets | Sécurité · Back | À faire |
| [181](https://github.com/abdellah-get/JEE-platform/issues/181) | Concurrence & atomicité DB (RSVP, membres projet, budgets, notes de frais, recrutement) | Back | À faire |
| [179](https://github.com/abdellah-get/JEE-platform/issues/179) | I/O hors transaction (SMTP/S3), Digest isolé, suppression blobs & fixes métier Finance/Dashboard/Tâches | Back | À faire |
| [182](https://github.com/abdellah-get/JEE-platform/issues/182) | Scalabilité N+1, compatibilité PostgreSQL, sécurité CSV/LIKE/Uploads & suite tests P11/P12 | Back · Sécurité | À faire |
| [180](https://github.com/abdellah-get/JEE-platform/issues/180) | Sécurité Frontend, upgrade Next.js, Lint, headers CSP & correctifs UI (CRM/Recrutement/SSE/A11y) | Front · Sécurité | À faire |

---

## 3. Critères de succès P13

- Plusieurs onglets ouverts sur le même compte rafraîchissent leur session sans se déconnecter mutuellement.
- Aucun endpoint d'authentification ou 2FA n'est contournable via `X-Forwarded-For` ou variation d'URI.
- Aucune opération concurrente (RSVP, équipe projet, budget, note de frais, codes 2FA) ne génère de 500 ni d'état incohérent.
- `BUREAU` ne peut jamais désactiver/modifier `ADMIN_TECH`, ni accéder aux données CRM/Projets hors périmètre.
- Build Next.js à jour (sans CVE critique), `npm run lint` vert en CI, Testcontainers PostgreSQL actif.
