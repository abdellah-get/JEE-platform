# État du projet — JEE Platform

Document de suivi vivant. Mis à jour à chaque mission terminée ou avancement notable.

**Dernière mise à jour :** 2026-11-30  
**Board GitHub :** [JEE Platform — Missions](https://github.com/users/abdellah-get/projects/6)  
**Étude post-P4 :** [docs/ETUDE-AMELIORATIONS.md](./docs/ETUDE-AMELIORATIONS.md)  
**Étude P8 :** [docs/ETUDE-P8.md](./docs/ETUDE-P8.md)  
**Étude P9–P11 :** [docs/ETUDE-P9.md](./docs/ETUDE-P9.md)  
**Étude P13 :** [docs/ETUDE-P13.md](./docs/ETUDE-P13.md)

---

## Résumé

| Phase | Statut        | Progression |
|-------|---------------|-------------|
| P0 Fondations | **Terminé** | 7/7 missions |
| P1 Projets & RBAC | **Terminé** | 5/5 |
| P2 Tâches Kanban | **Terminé** | 4/4 |
| P3 Annonces & Dashboard | **Terminé** | 2/2 |
| P4 Polish | **Terminé** | 2/2 |
| P5 Prod & auth | **Terminé** | 6/6 (#45–#50) |
| P6 Collaboration UX | **Terminé** | 6/6 (#51–#56) |
| P7 Reporting & qualité | **Terminé** | 6/6 (#57–#62) |
| P8 Sécurité session & UX SaaS | **Terminé** | 13/13 (#87–#99) |
| P9 Fiabiliser | **Terminé** | 8/8 (#140–#147) |
| P10 Quotidien club | **Terminé** | 7/7 (#148–#154) |
| P11 Junior-Entreprise | **Terminé** | 5/5 (#155–#159) |
| P12 Polish club | **Terminé** | 3/3 (#166–#168) |
| P13 Sécurité, concurrence & fiabilisation | **En cours** | 1/7 (#176–#182) |

Étude P9–P11 : [docs/ETUDE-P9.md](./docs/ETUDE-P9.md) · Étude P13 : [docs/ETUDE-P13.md](./docs/ETUDE-P13.md) · Board : [JEE Platform — Missions](https://github.com/users/abdellah-get/projects/6)

---

## Missions

### P0 — Fondations

| # | Mission | Statut |
|---|---------|--------|
| 1 | Initialiser le monorepo Spring Boot + Next.js | **Terminé** |
| 2 | Schéma PostgreSQL + Flyway (User, roles) | **Terminé** |
| 3 | Auth JWT (login, refresh, logout) | **Terminé** |
| 4 | Pages auth frontend | **Terminé** |
| 5 | Layout app + middleware routes protégées | **Terminé** |
| 6 | Profil /me + page /profile | **Terminé** |
| 7 | CI GitHub Actions + déploiement | **Terminé** |

### P1 — Projets & RBAC

| # | Mission | Statut |
|---|---------|--------|
| 8 | API CRUD projets + désignation chef | **Terminé** |
| 9 | ProjectMember + gestion équipe | **Terminé** |
| 10 | Isolation accès projet (tests) | **Terminé** |
| 11 | Pages projets | **Terminé** |
| 12 | Admin membres et rôles club | **Terminé** |

### P2 — Tâches Kanban

| # | Mission | Statut |
|---|---------|--------|
| 13 | API tâches | **Terminé** |
| 14 | Kanban frontend | **Terminé** |
| 15 | Calcul % avancement | **Terminé** |
| 16 | Page Mes tâches `/tasks` | **Terminé** |

### P3 — Annonces & Dashboard

| # | Mission | Statut |
|---|---------|--------|
| 17 | API + pages Annonces | **Terminé** |
| 18 | Dashboard membre et bureau | **Terminé** |

### P4 — Polish

| # | Mission | Statut |
|---|---------|--------|
| 19 | UX mobile + polish UI | **Terminé** |
| 20 | Seed data demo + doc admin | **Terminé** |

### P5 — Production & auth

| # | Mission | Statut |
|---|---------|--------|
| 45 | H2 console local-only + fail-fast JWT secret | **Terminé** |
| 46 | Reset MDP API + email + UI forgot/reset | **Terminé** |
| 47 | Rate-limit endpoints auth | **Terminé** |
| 48 | Refresh silencieux sur 401 | **Terminé** |
| 49 | Restriction inscription (domaine / approbation) | **Terminé** |
| 50 | Dockerfile backend + DEPLOY.md (V1–V5) | **Terminé** |

### P6 — Collaboration & UX tâches

| # | Mission | Statut |
|---|---------|--------|
| 51 | Kanban : due dates, description, panneau édition | **Terminé** |
| 52 | Persister reorder Kanban (`sortOrder`) | **Terminé** |
| 53 | Edit annonce + badges overdue | **Terminé** |
| 54 | Unifier EmptyState / Loading / toasts | **Terminé** |
| 55 | Commentaires sur tâches | **Terminé** |
| 56 | Notifications in-app | **Terminé** |

### P7 — Reporting, hardening, qualité

| # | Mission | Statut |
|---|---------|--------|
| 57 | Dashboard bureau enrichi + export CSV | **Terminé** |
| 58 | Rotation / révocation refresh tokens | **Terminé** |
| 59 | E2E smoke CI | **Terminé** |
| 60 | Permissions tâches (delete chef/bureau) | **Terminé** |
| 61 | Pass accessibilité | **Terminé** |
| 62 | Stretch : activity feed (piste A) | **Terminé** |

### P8 — Sécurité session, UX SaaS & JE élargie

| # | Mission | Statut |
|---|---------|--------|
| [87](https://github.com/abdellah-get/JEE-platform/issues/87) | Révoquer refresh tokens au change/reset MDP | **Terminé** |
| [88](https://github.com/abdellah-get/JEE-platform/issues/88) | Anti-CSRF refresh / logout | **Terminé** |
| [89](https://github.com/abdellah-get/JEE-platform/issues/89) | Middleware `/notifications` + a11y filtres | **Terminé** |
| [90](https://github.com/abdellah-get/JEE-platform/issues/90) | Prod safety SEED + approval/domaines | **Terminé** |
| [91](https://github.com/abdellah-get/JEE-platform/issues/91) | Recherche client (projets, annonces, membres) | **Terminé** |
| [92](https://github.com/abdellah-get/JEE-platform/issues/92) | TanStack Query autour de `api.ts` | **Terminé** |
| [93](https://github.com/abdellah-get/JEE-platform/issues/93) | ConfirmDialog + focus trap + a11y cloche | **Terminé** |
| [94](https://github.com/abdellah-get/JEE-platform/issues/94) | Headers + rate-limit refresh/reset + health DB | **Terminé** |
| [95](https://github.com/abdellah-get/JEE-platform/issues/95) | Élargir E2E | **Terminé** |
| [96](https://github.com/abdellah-get/JEE-platform/issues/96) | Pièces jointes / livrables | **Terminé** |
| [97](https://github.com/abdellah-get/JEE-platform/issues/97) | Événements + calendrier | **Terminé** |
| [98](https://github.com/abdellah-get/JEE-platform/issues/98) | Access token hors localStorage | **Terminé** |
| [99](https://github.com/abdellah-get/JEE-platform/issues/99) | Pagination + OpenAPI + Actuator | **Terminé** |

### P9 — Fiabiliser (perf, stockage, data, a11y)

| # | Mission | Statut |
|---|---------|--------|
| [140](https://github.com/abdellah-get/JEE-platform/issues/140) | Pagination JPA réelle (`PageResponse.slice`) | **Terminé** |
| [141](https://github.com/abdellah-get/JEE-platform/issues/141) | Corriger N+1 projets + commentaires | **Terminé** |
| [142](https://github.com/abdellah-get/JEE-platform/issues/142) | Attachments S3/R2 + MIME sniff | **Terminé** |
| [143](https://github.com/abdellah-get/JEE-platform/issues/143) | Généraliser TanStack Query | **Terminé** |
| [144](https://github.com/abdellah-get/JEE-platform/issues/144) | Recherche serveur + Cmd+K | **Terminé** |
| [145](https://github.com/abdellah-get/JEE-platform/issues/145) | Focus trap drawer/cloche + bottom nav | **Terminé** |
| [146](https://github.com/abdellah-get/JEE-platform/issues/146) | E2E admin + attachments + notifs | **Terminé** |
| [147](https://github.com/abdellah-get/JEE-platform/issues/147) | Prod hardening OpenAPI + refresh reuse + batch notifs | **Terminé** |

### P10 — Quotidien club

| # | Mission | Statut |
|---|---------|--------|
| [148](https://github.com/abdellah-get/JEE-platform/issues/148) | Calendrier vue semaine / agenda | **Terminé** |
| [149](https://github.com/abdellah-get/JEE-platform/issues/149) | RSVP / présence événements | **Terminé** |
| [150](https://github.com/abdellah-get/JEE-platform/issues/150) | Digest email + préférences notifs | **Terminé** |
| [151](https://github.com/abdellah-get/JEE-platform/issues/151) | Preview PJ + markdown annonces | **Terminé** |
| [152](https://github.com/abdellah-get/JEE-platform/issues/152) | Audit log actions admin | **Terminé** |
| [153](https://github.com/abdellah-get/JEE-platform/issues/153) | Landing enrichie + inscription en attente | **Terminé** |
| [154](https://github.com/abdellah-get/JEE-platform/issues/154) | Vue charge membre cross-projets | **Terminé** |

### P11 — Junior-Entreprise

| # | Mission | Statut |
|---|---------|--------|
| [155](https://github.com/abdellah-get/JEE-platform/issues/155) | CRM missions (leads, devis, contrats) | **Terminé** |
| [156](https://github.com/abdellah-get/JEE-platform/issues/156) | Finance légère (budget, notes de frais) | **Terminé** |
| [157](https://github.com/abdellah-get/JEE-platform/issues/157) | Pipeline recrutement + pôles | **Terminé** |
| [158](https://github.com/abdellah-get/JEE-platform/issues/158) | Notifs temps réel (SSE/WebSocket) | **Terminé** |
| [159](https://github.com/abdellah-get/JEE-platform/issues/159) | 2FA et/ou SSO campus | **Terminé** |

### P12 — Polish club

| # | Mission | Statut |
|---|---------|--------|
| [166](https://github.com/abdellah-get/JEE-platform/issues/166) | Invite email équipe projet | **Terminé** |
| [167](https://github.com/abdellah-get/JEE-platform/issues/167) | Archive / suppression projet | **Terminé** |
| [168](https://github.com/abdellah-get/JEE-platform/issues/168) | E2E P11 CRM / finance / recrutement | **Terminé** |

### P13 — Sécurité, concurrence & fiabilisation

| # | Mission | Statut |
|---|---------|--------|
| [176](https://github.com/abdellah-get/JEE-platform/issues/176) | Rate-limit 2FA/IP, concurrence `/auth/refresh` multi-onglets & `SecurityConfig` `ASYNC`/`ERROR` | **Implémenté (local)** |
| [177](https://github.com/abdellah-get/JEE-platform/issues/177) | Durcissement 2FA (codes secours atomiques, anti-rejeu TOTP, chiffrement secret & `DELETE` format) | À faire |
| [178](https://github.com/abdellah-get/JEE-platform/issues/178) | RBAC strict `ADMIN_TECH`, révocation session/SSE & garde-fous CRM / Projets | À faire |
| [181](https://github.com/abdellah-get/JEE-platform/issues/181) | Concurrence & atomicité DB (RSVP, membres projet, budgets, notes de frais, recrutement) | À faire |
| [179](https://github.com/abdellah-get/JEE-platform/issues/179) | I/O hors transaction (SMTP/S3), Digest isolé, suppression blobs & fixes Finance/Dashboard/Tâches | À faire |
| [182](https://github.com/abdellah-get/JEE-platform/issues/182) | Scalabilité N+1, PostgreSQL, sécurité CSV/LIKE/Uploads & suite tests P11/P12 | À faire |
| [180](https://github.com/abdellah-get/JEE-platform/issues/180) | Sécurité Frontend, upgrade Next.js, Lint, headers CSP & correctifs UI | À faire |

---

## Journal des réalisations

### 2026-11-30 — Mission #176 implémentée (Rate-limit 2FA/IP, refresh multi-onglets, ASYNC/ERROR) — P13

**Fait :**
- `AuthRateLimitFilter` / `AuthRateLimiter` / `AuthRateLimitProperties` : couverture 2FA (`/auth/2fa/verify`, `/me/2fa/setup`, `/me/2fa/confirm`, `DELETE /me/2fa`), normalisation des URI, `trustForwardedHeaders=false` par défaut (dernier hop uniquement si activé), map bornée (`maxKeys=10_000`) avec éviction
- `RefreshTokenRepository` (`@Lock(PESSIMISTIC_WRITE)`) + `AuthService` + `frontend/src/lib/api.ts` (`navigator.locks` + `BroadcastChannel` en mémoire uniquement) : plus de perte de session en rafraîchissement multi-onglets
- `SecurityConfig` (`DispatcherType.ASYNC` + `ERROR`) & `ApiExceptionHandler` (400/405/409 JSON au lieu de 401 sur `/error`)
- Tests Maven **59/59** verts, `npx tsc --noEmit` vert, Playwright `auth-token-storage.spec.ts` **2/2** verts (dont test multi-onglets), vérifié en direct sur `8082`

**Prochaine mission :** [#177](https://github.com/abdellah-get/JEE-platform/issues/177) — Durcissement 2FA (codes secours atomiques, anti-rejeu TOTP, chiffrement secret & `DELETE` format).

### 2026-11-10 — Missions #166–#168 terminées (invite, archive, E2E P11) — P12 clos

**Fait :**
- Invite membre par email (ajout si compte existant + MailService)
- DELETE projet soft ARCHIVE / hard cascade (bureau) + UI confirmation
- Playwright `p11-modules.spec.ts` (CRM, finance, recrutement)

**Prochaine étape :** usage réel / backlog opportuniste.

### 2026-11-10 — Missions #157–#159 terminées (recrutement, SSE, 2FA) — P11 clos

**Fait :**
- Pôles + pipeline recrutement (CANDIDATURE→ENTRETIEN→DECISION) sync membership (V18), UI Kanban bureau
- SSE notifs authentifié (`/notifications/stream`) + fallback polling 60s ; doc limites Render
- TOTP 2FA optionnel + recovery codes + challenge login ; SSO campus reporté (pas d’IdP)

**Prochaine étape :** polish / usage réel ou backlog hors P11.

### 2026-11-10 — Missions #154–#156 terminées (charge, CRM, finance) — P10 clos

**Fait :**
- Workload bureau : API + table heatmap + filtres projet/priorité + export CSV (`/admin/workload`)
- CRM MVP : leads / missions / devis / contrats (Flyway V16), authz bureau/chef, UI listes + fiche
- Finance légère : budget projet + notes de frais + validation bureau + export CSV (Flyway V17)

**Prochaine mission :** [#157](https://github.com/abdellah-get/JEE-platform/issues/157) — pipeline recrutement + pôles.

### 2026-11-10 — Missions #151–#153 terminées (preview/markdown, audit, landing)

**Fait :**
- Aperçu images/PDF des PJ + markdown sécurisé (éditeur + rendu) pour annonces
- Table `audit_events` + API `/admin/audit` + UI filtres ; écriture sur actions admin
- Landing brand/valeur + page `/pending` après inscription ; lien login si compte en attente

**Prochaine mission :** [#154](https://github.com/abdellah-get/JEE-platform/issues/154) — vue charge membre cross-projets.

### 2026-11-10 — Missions #148–#150 terminées (calendrier, RSVP, digest)

**Fait :**
- Calendrier : vues Mois / Semaine / Agenda + navigation prev/next/today
- RSVP événements (GOING/MAYBE/DECLINED) + API + UI fiche + notif créateur
- Préférences notifs + digest email (cron, LoggingMail/SMTP) sur `/profile`

**Prochaine mission :** [#151](https://github.com/abdellah-get/JEE-platform/issues/151) — preview PJ + markdown (faite le même jour).

### 2026-11-10 — Missions #145–#147 terminées (a11y mobile, E2E, hardening) — P9 clos

**Fait :**
- Focus trap drawer + NotificationBell ; bottom nav mobile (Tâches / Calendrier / Notifs / Plus)
- E2E `admin` / `attachments` / `notifications`
- `ProductionSafetyValidator` refuse springdoc en prod-like ; refresh reuse → `revokeAllForUser` ; batch `saveAll` notifs pin
- SECURITY.md (health 200 vs Actuator readiness) + `SPRINGDOC_ENABLED=false` en profil prod

**Prochaine mission :** [#148](https://github.com/abdellah-get/JEE-platform/issues/148) — calendrier vue semaine / agenda (P10) → faite le même jour.

### 2026-11-10 — Missions #142–#144 terminées (S3/MIME, Query, Cmd+K)

**Fait :**
- `ATTACHMENTS_BACKEND=local|s3` + `S3AttachmentStorage` (R2/S3) ; sniff MIME magic bytes
- TanStack Query étendu (annonces, events, calendrier, projet, admin) + `query-keys`
- `GET /api/v1/search` + palette ⌘K dans AppShell
- Docs DEPLOY + étude P9

**Prochaine mission :** [#145](https://github.com/abdellah-get/JEE-platform/issues/145) — focus trap drawer/cloche + bottom nav.

### 2026-11-10 — Missions #140 + #141 terminées (pagination JPA + N+1)

**Fait :**
- Listes API paginées en SQL via `Pageable` + `PageResponse.from` (projets, annonces, events, notifs, admin users, mes tâches)
- Batch rôles projet (`findByUserIdAndProjectIdIn`) et auteurs commentaires / annonces / events
- Mes tâches : filtre visibilité en JPQL (`findAssignedToVisibleProjects`)
- Tests controllers concernés verts

**Prochaine mission :** [#142](https://github.com/abdellah-get/JEE-platform/issues/142) — attachments S3/R2 + MIME sniff.

### 2026-11-10 — Backlog P9–P11 créé sur GitHub

**Fait :**
- Labels `phase:P9` / `P10` / `P11` + milestones associés
- 20 issues (#140–#159) ajoutées au board [JEE Platform — Missions](https://github.com/users/abdellah-get/projects/6)
- Étude : [docs/ETUDE-P9.md](./docs/ETUDE-P9.md)

**Prochaine mission :** [#140](https://github.com/abdellah-get/JEE-platform/issues/140) — pagination JPA réelle.

### 2026-10-25 — Mission #99 terminée (pagination + OpenAPI + Actuator)

**Fait :**
- `PageResponse` + `page`/`size` sur projets, annonces, événements, notifications, admin users, mes tâches
- springdoc OpenAPI 3.2 + Swagger UI (auth JWT) ; Actuator health + probes publics
- Front `PaginationBar` ; docs SECURITY / DEPLOY

**Prochaine mission :** backlog P8 terminé (#87–#99) — polish / ops selon besoin.

### 2026-10-25 — Mission #98 terminée (access token hors localStorage)

**Fait :**
- Access JWT en mémoire uniquement ; purge legacy `jee_access_token`
- Boot / 401 : reprise via cookie HttpOnly `refresh` ; `jee_auth` hint ~7j
- SECURITY.md (checklist XSS) + E2E `auth-token-storage.spec.ts`

**Prochaine mission :** [#99](https://github.com/abdellah-get/JEE-platform/issues/99) — pagination + OpenAPI + Actuator.

### 2026-10-25 — Mission #97 terminée (événements + calendrier)

**Fait :**
- Flyway **V11** `club_events` + **V12** notif `EVENT_PINNED`
- API CRUD `/api/v1/events` (bureau) + `/api/v1/calendar?from&to` (événements + due dates visibles)
- UI liste/détail/création + vue calendrier mensuelle ; nav + middleware
- Notif optionnelle à l’épinglage ; seed demo ; E2E `events.spec.ts`

**Prochaine mission :** [#98](https://github.com/abdellah-get/JEE-platform/issues/98) — access token hors localStorage.

### 2026-10-25 — Mission #96 terminée (pièces jointes / livrables)

**Fait :**
- Flyway **V10** `project_attachments` + stockage local (`AttachmentStorage`)
- API list/upload/download/delete (authz membre ; delete uploader/chef/bureau)
- Contrôles type MIME + taille 5 Mo
- UI livrables sur fiche projet

**Prochaine mission :** [#97](https://github.com/abdellah-get/JEE-platform/issues/97) — événements + calendrier.

### 2026-10-25 — Mission #95 terminée (élargir E2E)

**Fait :**
- Specs Playwright : logout, filtres Mes tâches, lecture/création annonce (bureau)
- Helper `e2e/helpers.ts` ; doc `E2E.md` mise à jour

**Prochaine mission :** [#96](https://github.com/abdellah-get/JEE-platform/issues/96) — pièces jointes / livrables.

### 2026-10-25 — Mission #94 terminée (headers + rate-limit + health DB)

**Fait :**
- Headers : Referrer-Policy, X-Frame-Options DENY (SAMEORIGIN si H2), HSTS si cookie secure
- Rate-limit : `/auth/refresh` + `/auth/reset-password`
- Health : probe JDBC `db=UP|DOWN` (503 si DOWN)
- DEPLOY checklist Flyway V1–V9

**Prochaine mission :** [#95](https://github.com/abdellah-get/JEE-platform/issues/95) — élargir E2E.

### 2026-10-25 — Mission #93 terminée (ConfirmDialog + a11y)

**Fait :**
- `ConfirmDialog` (alertdialog + focus trap) pour delete annonce / commentaire / tâche
- `useFocusTrap` sur `TaskEditPanel` (focus initial + restore)
- `NotificationBell` : `aria-expanded`, `aria-controls`, `role="dialog"`, Escape

**Prochaine mission :** [#94](https://github.com/abdellah-get/JEE-platform/issues/94) — headers + rate-limit refresh/reset + health DB.

### 2026-10-25 — Mission #92 terminée (TanStack Query)

**Fait :**
- `@tanstack/react-query` + `QueryClientProvider`
- Queries : dashboard, projects, my-tasks, notifications (+ unread count polling 60s)
- Invalidation après mark read / mark all / create project
- `query-keys.ts`

**Prochaine mission :** [#93](https://github.com/abdellah-get/JEE-platform/issues/93) — ConfirmDialog + focus trap + a11y cloche.

### 2026-10-25 — Mission #91 terminée (recherche client)

**Fait :**
- `SearchInput` accessible (label, type search, bouton Effacer)
- Filtre client sur projets, annonces, admin membres
- EmptyState « Aucun résultat » + clear

**Prochaine mission :** [#92](https://github.com/abdellah-get/JEE-platform/issues/92) — TanStack Query autour de `api.ts`.

### 2026-10-25 — Mission #90 terminée (prod safety SEED + inscription)

**Fait :**
- `ProductionSafetyValidator` refuse `SEED_ENABLED=true`, domaines vides, `REGISTRATION_REQUIRE_APPROVAL≠true` en prod-like
- `application-prod.properties` : approval `true` + domaines ENSEM par défaut
- Tests unitaires + `DEPLOY.md` / `SECURITY.md`

**Prochaine mission :** [#91](https://github.com/abdellah-get/JEE-platform/issues/91) — recherche client (projets, annonces, membres).

### 2026-10-25 — Mission #88 terminée (anti-CSRF refresh / logout)

**Fait :**
- `AuthCookieCsrfFilter` : header `X-Requested-With: XMLHttpRequest` + contrôle `Origin` vs `CORS_ORIGINS`
- Front (`api.ts`) envoie le header sur refresh silencieux / explicite et logout
- Tests : 403 sans header / Origin hostile ; SECURITY.md mis à jour

**Prochaine mission :** [#90](https://github.com/abdellah-get/JEE-platform/issues/90) — prod safety SEED + approval/domaines (#89 déjà terminé).

### 2026-10-25 — Mission #87 terminée (révoquer refresh au change/reset MDP)

**Fait :**
- `RefreshTokenRepository.revokeAllForUser` (bulk, flush + clear)
- `MeService.changePassword` et `PasswordResetService.resetPassword` révoquent toutes les sessions refresh
- Tests MockMvc : refresh → 401 après change/reset ; `docs/SECURITY.md` mis à jour

**Prochaine mission :** [#88](https://github.com/abdellah-get/JEE-platform/issues/88) — anti-CSRF sur `/auth/refresh` et `/logout`.

### 2026-10-25 — Mission #62 terminée (fil d’activité projet) — fin P7

**Fait :**
- Flyway **V9** `project_activities` (création / statut / suppression tâche, membre ajouté / retiré)
- `GET /api/v1/projects/{id}/activity` (membres du projet uniquement)
- UI « Activité récente » sur la fiche projet
- **Phase P7 = complète**

### 2026-10-25 — Mission #61 terminée (pass accessibilité)

**Fait :**
- `Field` : `error` / `describedBy` / `aria-invalid` + alert liées aux champs
- Auth + profil : erreurs formulaire liées via `aria-describedby`
- AppShell : landmarks `nav` / `main`, skip link, `aria-expanded` menu
- Kanban : flèches clavier (colonne + ordre) + labels ARIA

**Prochaine mission :** [#62](https://github.com/abdellah-get/JEE-platform/issues/62) — stretch activity feed / pièces jointes.

### 2026-10-25 — Mission #60 terminée (permissions delete tâches)

**Fait :**
- `DELETE /tasks/{id}` réservé chef projet / BUREAU / ADMIN_TECH (403 contributeur, 404 hors projet)
- UI Kanban : bouton Supprimer masqué si non autorisé
- Tests d’isolement mis à jour

**Prochaine mission :** [#61](https://github.com/abdellah-get/JEE-platform/issues/61) — pass accessibilité.

### 2026-10-24 — Mission #59 terminée (E2E smoke CI)

**Fait :**
- Playwright smoke : login → dashboard → projet seed → Kanban
- Job CI `e2e` : API seedée (H2) + Next build + Chromium
- Doc [`docs/E2E.md`](./docs/E2E.md)

**Prochaine mission :** [#60](https://github.com/abdellah-get/JEE-platform/issues/60) — permissions tâches (delete chef/bureau).

### 2026-10-24 — Mission #58 terminée (rotation / révocation refresh tokens)

**Fait :**
- Flyway **V8** `refresh_tokens` (hash SHA-256, expires, revoked)
- Login / register / refresh persist le refresh ; refresh = rotation (ancien révoqué)
- Logout révoque le token du cookie + clear cookie
- Tests auth : rotation + révocation après logout

**Prochaine mission :** [#59](https://github.com/abdellah-get/JEE-platform/issues/59) — E2E smoke CI.

### 2026-10-24 — Mission #57 terminée (dashboard bureau + export CSV)

**Fait :**
- KPI bureau enrichis : projets par statut, avancement moyen, tâches overdue
- `GET /api/v1/dashboard/export.csv` (BUREAU / ADMIN_TECH) — projets + progress + tâches ouvertes / overdue
- UI dashboard : bloc statuts / avg / overdue + bouton **Exporter CSV**

**Prochaine mission :** [#58](https://github.com/abdellah-get/JEE-platform/issues/58) — rotation / révocation refresh tokens.

### 2026-10-24 — Mission #56 terminée (notifications in-app) — fin P6

**Fait :**
- Flyway **V7** `notifications` (`TASK_ASSIGNED`, `ANNOUNCEMENT_PINNED`)
- API liste / unread-count / mark read / read-all
- Hooks : assignation tâche + annonce épinglée
- Badge cloche AppShell + page `/notifications`
- **Phase P6 = complète**

**Prochaine phase :** P7 — Reporting & qualité (#57…).

### 2026-10-24 — Mission #55 terminée (commentaires tâches)

**Fait :**
- Flyway **V6** `task_comments`
- API : `GET/POST /tasks/{id}/comments`, `PATCH/DELETE /comments/{id}`
- Isolation projet (404 hors équipe) ; edit auteur ; delete auteur/chef/bureau
- UI commentaires dans `TaskEditPanel`

**Prochaine mission :** [#56](https://github.com/abdellah-get/JEE-platform/issues/56) — notifications in-app.

### 2026-10-24 — Mission #54 terminée (EmptyState / Loading / toasts)

**Fait :**
- Dashboard, `/tasks`, Kanban, profil, admin : `LoadingBlock` + `EmptyState` (+ compact)
- Toasts sur profil, admin membres/rôles, Kanban CRUD, édition annonce
- Pages projets/annonces restantes migrées vers `LoadingBlock`

**Prochaine mission :** [#55](https://github.com/abdellah-get/JEE-platform/issues/55) — commentaires sur tâches.

### 2026-10-24 — Mission #53 terminée (edit annonce + badges overdue)

**Fait :**
- UI édition titre / corps sur `/announcements/[id]` (PATCH existant)
- Badges « En retard » / « Bientôt » (≤ 3 j) sur dashboard, `/tasks`, Kanban
- Helpers `dueUrgency` + composant `DueBadge`
- Test API PATCH title/body (bureau OK, membre 403)

**Prochaine mission :** [#54](https://github.com/abdellah-get/JEE-platform/issues/54) — unifier EmptyState / Loading / toasts.

### 2026-10-24 — Mission #52 terminée (persister reorder Kanban)

**Fait :**
- `PUT /api/v1/projects/{id}/tasks/reorder` : status + `sortOrder = index`
- Kanban : drop sur carte (insert before) ou colonne (fin) → ordre persisté
- Création : `sortOrder` = count dans la colonne cible
- Test API reorder + ordre stable au GET

**Prochaine mission :** [#53](https://github.com/abdellah-get/JEE-platform/issues/53) — edit annonce + badges overdue.

### 2026-10-24 — Mission #51 terminée (Kanban due dates / panneau édition)

**Fait :**
- Création tâche : description + échéance (en plus titre / priorité / assigné)
- Panneau latéral d’édition (`TaskEditPanel`) : titre, description, priorité, échéance, assigné
- Cartes Kanban + `/tasks` : extrait description, échéance formatée, surbrillance overdue
- Endpoints existants `POST/PATCH` tâches (pas de changement API)

**Prochaine mission :** [#52](https://github.com/abdellah-get/JEE-platform/issues/52) — persister reorder Kanban (`sortOrder`).

### 2026-10-24 — Mission #50 terminée (Dockerfile + DEPLOY) — fin P5

**Fait :**
- `backend/Dockerfile` multi-stage (JDK 21 → JRE) + `.dockerignore`
- `docs/DEPLOY.md` : Flyway V1–V5, Render Java/Docker, variables prod
- Scripts smoke `scripts/smoke-api.sh` / `.ps1`
- **Phase P5 = complète**

**Prochaine phase :** P6 — Collaboration & UX (#51…).

### 2026-10-24 — Mission #49 terminée (restriction inscription)

**Fait :**
- Allowlist domaines email (`REGISTRATION_ALLOWED_DOMAINS`, défaut `ensem.ac.ma,ensem.jee`)
- Option `REGISTRATION_REQUIRE_APPROVAL` → compte inactif jusqu’activation bureau
- UI register : message domaine / pending ; admin membres : badge attente
- Tests reject domaine + flux approbation

**Prochaine mission :** [#50](https://github.com/abdellah-get/JEE-platform/issues/50) — Dockerfile + DEPLOY.

### 2026-10-24 — Mission #48 terminée (refresh silencieux 401)

**Fait :**
- `apiFetch` : sur 401 → un refresh cookie puis retry (hors `/api/v1/auth/**`)
- Single-flight `silentRefresh` + sync `AuthContext` via `setAuthSessionHandlers`
- Échec refresh → clear session + redirect `/login?next=…`
- Doc SECURITY

**Prochaine mission :** [#49](https://github.com/abdellah-get/JEE-platform/issues/49) — restriction inscription.

### 2026-10-24 — Mission #47 terminée (rate-limit auth)

**Fait :**
- Filtre `AuthRateLimitFilter` sur login / register / forgot-password
- Limite par IP + endpoint (sliding window in-memory), `429` + `Retry-After`
- Config `app.auth.rate-limit.*` / env `AUTH_RATE_LIMIT_*`
- Tests unitaires + intégration dépassement

**Prochaine mission :** [#48](https://github.com/abdellah-get/JEE-platform/issues/48) — refresh silencieux 401.

### 2026-10-24 — Mission #46 terminée (reset mot de passe)

**Fait :**
- Flyway V5 `password_reset_tokens` (hash SHA-256, TTL, single-use)
- `POST /api/v1/auth/forgot-password` + `POST /api/v1/auth/reset-password`
- Mail : log local (`LoggingMailService`) ou SMTP si `spring.mail.host` (Brevo…)
- Front `/forgot-password` + `/reset-password` branchés
- Tests flux complet + anti-énumération

**Prochaine mission :** [#47](https://github.com/abdellah-get/JEE-platform/issues/47) — rate-limit auth.

### 2026-10-24 — Mission #45 terminée (H2 + JWT fail-fast)

**Fait :**
- Profil `local` par défaut : console H2 uniquement via `application-local.properties`
- Profil `prod` : H2 off, cookies secure
- `ProductionSafetyValidator` : refuse secret JWT par défaut / trop court si prod, `JWT_COOKIE_SECURE`, ou Postgres
- Security : `/h2-console/**` permitAll seulement si console activée
- Tests unitaires + doc SECURITY / DEPLOY / README

**Prochaine mission :** [#46](https://github.com/abdellah-get/JEE-platform/issues/46) — Reset MDP + email.

### 2026-10-24 — Étude d’améliorations + board P5–P7

**Fait :**
- Étude approfondie : [`docs/ETUDE-AMELIORATIONS.md`](./docs/ETUDE-AMELIORATIONS.md)
- 18 missions GitHub **#45–#62** (labels `phase:P5`…`P7`) ajoutées au board
- Priorité : prod/auth → finir UX tâches → collab/reporting

**Prochaine mission :** [#45](https://github.com/abdellah-get/JEE-platform/issues/45) — H2 + JWT fail-fast.

### 2026-10-24 — Missions #8 #9 #10 terminées (API projets)

**Fait :**
- Flyway `V2__create_projects.sql` : `projects` + `project_members`
- API `POST/GET/PATCH /api/v1/projects` + `GET/PUT …/members`
- `ProjectAccessService` : BUREAU/ADMIN voient tout ; membre hors équipe → **404**
- Création projet réservée au bureau ; chef désigné à la création
- Chef (ou bureau) gère l’équipe (`CHEF_PROJET` / `CONTRIBUTEUR`)
- Tests d’intégration isolation + CRUD équipe verts

**À retenir :**
- Rôle club ≠ rôle projet : `ClubRole` transverse, `ProjectRole` sur l’équipe
- 404 plutôt que 403 hors équipe pour ne pas révéler l’existence d’un projet

**Prochaine mission :** #11 — Pages projets (liste, new, detail, team).

### 2026-10-24 — Mission #11 terminée (pages projets)

**Fait :**
- `/projects`, `/projects/new`, `/projects/[id]`, `/team`, `/settings`
- Client API projets + `GET /api/v1/users` (annuaire pour composer l’équipe)
- Accès refusé propre (404 API / message UI)

**Prochaine mission :** #12 — Admin membres et rôles club.

### 2026-10-24 — Mission #12 terminée (fin P1)

**Fait :**
- API `GET/PATCH /api/v1/admin/users` (active + rôle)
- Bureau : activer/désactiver membres
- ADMIN_TECH uniquement : changer `ClubRole`
- Pages `/admin`, `/admin/members`, `/admin/roles`
- Garde-fous : pas de désactivation de soi, pas de suppression du dernier admin

**Phase P1 = complète.**  
**Prochaine phase :** P2 — Tâches Kanban (mission #13).

### 2026-10-24 — Missions #13–#16 terminées (fin P2)

**Fait :**
- Flyway V3 : table `tasks` + `projects.progress_percent`
- API `/projects/{id}/tasks`, `PATCH/DELETE /tasks/{id}`, `GET /me/tasks`
- Progress auto = DONE / total
- Kanban `/projects/[id]/tasks` (drag & drop + boutons)
- Page `/tasks` avec filtres statut / priorité / projet

**Phase P2 = complète.**  
**Prochaine phase :** P3 — Annonces & Dashboard (#17).

### 2026-10-24 — Missions #17 #18 terminées (fin P3)

**Fait :**
- Flyway V4 : `announcements` (pin urgent)
- API annonces (lecture tous, écriture bureau) + `GET /dashboard`
- Pages `/announcements`, `/new`, `/[id]`
- Dashboard : pins, projets, tâches ; KPI pour bureau/admin

**Phase P3 = complète.**  
**Prochaine phase :** P4 — Polish (#19 UX, #20 seed/doc).

### 2026-10-24 — Missions #19 #20 terminées (fin P4)

**Fait :**
- UX mobile : sidebar sticky/safe-area, Kanban scroll horizontal, empty/loading, toasts
- Seed demo (`SEED_ENABLED=true`) : users, projets, tâches, annonces
- Doc bureau : `docs/ADMIN.md`

**Toutes les phases P0–P4 du board sont livrées.**

### 2026-10-24 — Pipelines sécurité ajoutés

**Fait :**
- `security.yml` : Gitleaks (secrets), npm audit, Trivy (vulns), CodeQL
- `dependabot.yml` : npm + Maven + GitHub Actions (hebdo)
- Doc : `docs/SECURITY.md`

### 2026-10-24 — Mission #7 terminée (fin P0)

**Fait :**
- CI GitHub Actions : `.github/workflows/ci.yml` (Maven test + Next build)
- Guide déploiement : `docs/DEPLOY.md` (Neon + Render + Vercel)
- Prod-ready : `server.port=${PORT:8081}`, `CORS_ORIGINS` configurable

**Phase P0 fondations = complète.**  
Prochaine phase : **P1 — Projets & RBAC** (mission #8).

### 2026-10-24 — Mission #6 terminée

**Fait :**
- API `GET/PATCH /api/v1/me` + `POST /api/v1/me/password`
- `MeService` / `MeController` + tests
- Page `/profile` : édition prénom/nom + changement MDP
- Sync localStorage / sidebar après update

**À retenir :**
- `/me` lit l’utilisateur depuis le JWT (`SecurityContext`), pas depuis un id dans l’URL
- Changement MDP vérifie l’ancien hash BCrypt avant d’encoder le nouveau

**Prochaine mission :** #7 — CI GitHub Actions + déploiement Neon/Render/Vercel.

### 2026-10-24 — Mission #5 terminée

**Fait :**
- `middleware.ts` : routes protégées → redirect `/login?next=…` ; auth pages → `/dashboard` si session
- Cookies client `jee_auth` + `jee_role` (pour le middleware ; sécu réelle = JWT API)
- `AppShell` sidebar (Dashboard, Projets, Tâches, Annonces, Profil, Admin si BUREAU/ADMIN)
- Route group `(app)/` + placeholders projets / tâches / annonces / admin / profil
- Menu mobile (collapse)

**À retenir :**
- Middleware Edge ne doit pas importer du code qui utilise `document` / `localStorage`
- Admin masqué + bloqué si rôle insuffisant

**Prochaine mission :** #6 — Profil `/me` + page `/profile` (édition + MDP).

### 2026-10-24 — Mission #4 terminée

**Fait :**
- Client API (`src/lib/api.ts`) + stockage access token (`localStorage`)
- `AuthContext` : login / register / logout / refresh silencieux
- Pages : `/login`, `/register`, `/forgot-password`, `/reset-password`, `/dashboard`
- Redirect auto vers dashboard si déjà connecté ; dashboard protégé côté client
- Erreurs API affichées dans les formulaires
- Forgot/reset : UI prête (envoi email Brevo à brancher plus tard)

**À retenir :**
- Access token → `Authorization: Bearer` + `localStorage`
- Refresh cookie HttpOnly envoyé avec `credentials: "include"`
- Middleware Next.js « dur » = mission #5

**Prochaine mission :** #5 — Layout app + middleware routes protégées.

### 2026-10-24 — Mission #3 terminée

**Fait :**
- Spring Security + JWT (jjwt), BCrypt strength 12
- Endpoints : `POST /api/v1/auth/register|login|refresh|logout`
- Access token (JSON) + refresh token (cookie HttpOnly `refresh_token`)
- Filtre `JwtAuthenticationFilter` + `SecurityConfig` (stateless)
- `/api/v1/health` et `/api/v1/auth/**` publics ; reste authentifié
- CORS `localhost:3000` (prêt pour le front)
- Tests AuthController (register → login → refresh → logout + mauvais MDP)

**À retenir :**
- Access court (15 min) dans le header `Authorization: Bearer …`
- Refresh long (7 j) en cookie — le JS ne le lit pas (HttpOnly)
- Logout = suppression du cookie (JWT access reste valide jusqu’à expiration)

**Prochaine mission :** #4 — Pages auth frontend (login, register, reset).

### 2026-10-24 — Mission #2 terminée

**Fait :**
- Dépendances : JPA, `spring-boot-starter-flyway`, PostgreSQL, H2 (local)
- Migration Flyway `V1__create_users.sql` (table `users` + rôles club)
- Entité `User`, enum `ClubRole`, `UserRepository`
- Config DB via env (`DATABASE_URL`, etc.) — défaut local **H2 mémoire**
- `backend/.env.example` pour Neon
- Tests : context + save/find user (Flyway applique V1)

**À retenir (apprentissage) :**
- Flyway = scripts SQL versionnés ; Hibernate en `validate` (ne crée plus les tables)
- Sans `spring-boot-starter-flyway`, les migrations ne partent pas (juste `flyway-core` ne suffit pas en Boot 4)

**Prochaine mission :** #3 — Auth JWT (login, refresh, logout).

### 2026-10-23 — Mission #1 terminée

**Fait :**
- Monorepo créé : `backend/` + `frontend/`
- Backend Spring Boot **4.1.2** (Java 21), Maven Wrapper (`mvnw`)
- Endpoint santé : `GET /api/v1/health` (port local **8081**, 8080 réservé Oracle TNS)
- Frontend Next.js **15.5** (App Router, TypeScript, Tailwind)
- Page d’accueil placeholder JEE ENSEM
- `README.md` avec commandes de démarrage
- `.gitignore` racine
- Ce fichier `etat-de-projet.md`

**Structure :**
```
backend/   → API Spring Boot
frontend/  → Next.js
```

**Prochaine mission :** #2 — Schéma PostgreSQL + Flyway (User, rôles club).

---

## Décisions techniques figées

- Stack : Spring Boot + Next.js
- Échelle : &lt; ~50 membres, cloud low-cost
- Isolation projet : hors équipe = pas de contenu
- Rôles club : `MEMBRE`, `BUREAU`, `ADMIN_TECH`
- Rôles projet : `CHEF_PROJET`, `CONTRIBUTEUR`
