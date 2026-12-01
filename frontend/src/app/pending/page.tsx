"use client";

import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { Suspense } from "react";

import { AuthShell } from "@/components/auth/AuthShell";

/**
 * Fixed status codes only: `?code=` is never rendered as free text
 * (avoids phishing-style messages injected through crafted links).
 */
const PENDING_MESSAGES = {
  received:
    "Ta demande d’adhésion a bien été reçue. Tu recevras l’accès dès qu’un membre du bureau l’aura acceptée.",
  "under-review":
    "Ta demande est en cours d’examen par le bureau. Aucune action de ta part n’est nécessaire.",
} as const;

type PendingCode = keyof typeof PENDING_MESSAGES;

function isPendingCode(value: string | null): value is PendingCode {
  return value !== null && Object.prototype.hasOwnProperty.call(PENDING_MESSAGES, value);
}

function PendingContent() {
  const searchParams = useSearchParams();
  const raw = searchParams.get("code");
  const code: PendingCode = isPendingCode(raw) ? raw : "received";

  return (
    <AuthShell
      title="Demande en cours"
      subtitle="Le bureau traite les inscriptions avant d’ouvrir la plateforme."
    >
      <div className="space-y-4 text-sm text-ink">
        <p>{PENDING_MESSAGES[code]}</p>
        <p className="text-muted">
          En attendant, la connexion reste bloquée — c’est normal. Pas besoin de
          renvoyer le formulaire.
        </p>
        <div className="flex flex-col gap-2 pt-2">
          <Link href="/login" className="btn btn-primary w-full text-center">
            Retour à la connexion
          </Link>
          <Link
            href="/"
            className="block text-center text-sm font-medium text-muted underline"
          >
            Accueil
          </Link>
        </div>
      </div>
    </AuthShell>
  );
}

export default function PendingPage() {
  return (
    <Suspense
      fallback={
        <main className="flex min-h-screen items-center justify-center text-sm text-muted">
          Chargement…
        </main>
      }
    >
      <PendingContent />
    </Suspense>
  );
}
