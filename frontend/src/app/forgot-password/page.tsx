"use client";

import Link from "next/link";
import { FormEvent, useState } from "react";

import { AuthShell } from "@/components/auth/AuthShell";
import { Field } from "@/components/auth/Field";
import { ApiError, forgotPassword } from "@/lib/api";

export default function ForgotPasswordPage() {
  const [email, setEmail] = useState("");
  const [sent, setSent] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    setError(null);
    setSubmitting(true);
    try {
      await forgotPassword({ email: email.trim() });
      setSent(true);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Envoi impossible");
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <AuthShell
      title="Mot de passe oublié"
      subtitle="On t’envoie un lien sécurisé pour choisir un nouveau mot de passe."
    >
      {sent ? (
        <div className="space-y-5">
          <div
            role="status"
            className="rounded-xl border border-line bg-brand-soft/50 px-4 py-4 text-left"
          >
            <p className="font-[family-name:var(--font-syne)] text-base font-semibold text-ink">
              Vérifie ta boîte mail
            </p>
            <p className="mt-2 text-sm leading-relaxed text-muted">
              Si un compte existe pour{" "}
              <span className="font-medium text-ink">{email.trim()}</span>, un
              lien pour choisir un nouveau mot de passe vient d’être envoyé. Il
              reste valable 1 heure.
            </p>
            <p className="mt-2 text-sm leading-relaxed text-muted">
              Rien dans la boîte de réception ? Regarde les courriers
              indésirables.
            </p>
          </div>
          <Link href="/login" className="btn btn-primary w-full">
            Retour à la connexion
          </Link>
        </div>
      ) : (
        <form onSubmit={onSubmit} className="space-y-4" noValidate>
          <Field
            id="email"
            label="Email"
            type="email"
            value={email}
            onChange={setEmail}
            autoComplete="email"
            required
            error={error}
          />
          <button
            type="submit"
            disabled={submitting}
            className="btn btn-primary w-full"
          >
            {submitting ? "Envoi…" : "Envoyer le lien"}
          </button>
          <Link
            href="/login"
            className="block text-center text-sm text-muted hover:text-ink"
          >
            Retour
          </Link>
        </form>
      )}
    </AuthShell>
  );
}
