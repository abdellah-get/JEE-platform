"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useState, type FormEvent } from "react";

import { useToast } from "@/context/ToastContext";
import * as api from "@/lib/api";
import { ApiError } from "@/lib/api";
import { queryKeys } from "@/lib/query-keys";
import type {
  ContractStatus,
  CrmContract,
  CrmLead,
  CrmQuote,
  LeadStatus,
  QuoteStatus,
} from "@/lib/types";

export const LEAD_STATUSES: LeadStatus[] = ["NEW", "CONTACTED", "QUALIFIED", "LOST"];
export const QUOTE_STATUSES: QuoteStatus[] = ["DRAFT", "SENT", "ACCEPTED", "REJECTED"];
export const CONTRACT_STATUSES: ContractStatus[] = ["DRAFT", "SIGNED", "CLOSED"];

/** "12,5" or "12.50" (MAD) -> cents, or null when invalid. */
function parseAmountCents(raw: string): number | null {
  const cents = Math.round(parseFloat(raw.replace(",", ".")) * 100);
  return Number.isFinite(cents) && cents >= 0 ? cents : null;
}

function centsToInput(cents: number) {
  return (cents / 100).toFixed(2);
}

const fieldClass = "input-field text-sm";

/** Lead: company, contact, status and notes. */
export function LeadEditor({ accessToken, lead }: { accessToken: string; lead: CrmLead }) {
  const toast = useToast();
  const qc = useQueryClient();
  const [open, setOpen] = useState(false);
  const [companyName, setCompanyName] = useState("");
  const [contactName, setContactName] = useState("");
  const [contactEmail, setContactEmail] = useState("");
  const [status, setStatus] = useState<LeadStatus>(lead.status);
  const [notes, setNotes] = useState("");

  const save = useMutation({
    mutationFn: () =>
      api.updateCrmLead(accessToken, lead.id, {
        companyName: companyName.trim(),
        contactName: contactName.trim(),
        contactEmail: contactEmail.trim(),
        status,
        notes,
      }),
    onSuccess: () => {
      toast.success("Lead mis à jour.");
      setOpen(false);
      void qc.invalidateQueries({ queryKey: ["crm-leads"] });
      void qc.invalidateQueries({ queryKey: ["crm-missions"] });
    },
    onError: (err) =>
      toast.error(err instanceof ApiError ? err.message : "Mise à jour impossible"),
  });

  function openEditor() {
    setCompanyName(lead.companyName);
    setContactName(lead.contactName ?? "");
    setContactEmail(lead.contactEmail ?? "");
    setStatus(lead.status);
    setNotes(lead.notes ?? "");
    setOpen(true);
  }

  if (!open) {
    return (
      <button type="button" className="btn btn-secondary text-xs" onClick={openEditor}>
        Modifier
      </button>
    );
  }

  return (
    <form
      className="mt-3 grid gap-2 md:grid-cols-2"
      onSubmit={(e: FormEvent) => {
        e.preventDefault();
        if (companyName.trim()) save.mutate();
      }}
    >
      <label className="space-y-1 text-xs">
        <span className="text-muted">Entreprise</span>
        <input className={fieldClass} value={companyName} onChange={(e) => setCompanyName(e.target.value)} required />
      </label>
      <label className="space-y-1 text-xs">
        <span className="text-muted">Statut</span>
        <select className={fieldClass} value={status} onChange={(e) => setStatus(e.target.value as LeadStatus)}>
          {LEAD_STATUSES.map((s) => (
            <option key={s} value={s}>
              {s}
            </option>
          ))}
        </select>
      </label>
      <label className="space-y-1 text-xs">
        <span className="text-muted">Contact</span>
        <input className={fieldClass} value={contactName} onChange={(e) => setContactName(e.target.value)} />
      </label>
      <label className="space-y-1 text-xs">
        <span className="text-muted">Email du contact</span>
        <input className={fieldClass} type="email" value={contactEmail} onChange={(e) => setContactEmail(e.target.value)} />
      </label>
      <label className="space-y-1 text-xs md:col-span-2">
        <span className="text-muted">Notes</span>
        <textarea className={fieldClass} rows={2} value={notes} onChange={(e) => setNotes(e.target.value)} />
      </label>
      <div className="flex gap-2 md:col-span-2">
        <button type="submit" className="btn btn-primary text-xs" disabled={save.isPending || !companyName.trim()}>
          Enregistrer
        </button>
        <button type="button" className="btn btn-secondary text-xs" onClick={() => setOpen(false)}>
          Annuler
        </button>
      </div>
    </form>
  );
}

/** Quote: amount, status, validity date and notes. */
export function QuoteEditor({
  accessToken,
  missionId,
  quote,
}: {
  accessToken: string;
  missionId: string;
  quote: CrmQuote;
}) {
  const toast = useToast();
  const qc = useQueryClient();
  const [open, setOpen] = useState(false);
  const [amount, setAmount] = useState("");
  const [status, setStatus] = useState<QuoteStatus>(quote.status);
  const [validUntil, setValidUntil] = useState("");
  const [notes, setNotes] = useState("");

  const save = useMutation({
    mutationFn: () => {
      const amountCents = parseAmountCents(amount);
      if (amountCents === null) throw new ApiError(400, "Montant invalide");
      return api.updateCrmQuote(accessToken, quote.id, {
        amountCents,
        status,
        ...(validUntil ? { validUntil } : {}),
        notes,
      });
    },
    onSuccess: () => {
      toast.success("Devis mis à jour.");
      setOpen(false);
      void qc.invalidateQueries({ queryKey: queryKeys.crmMission(missionId) });
      void qc.invalidateQueries({ queryKey: ["crm-missions"] });
    },
    onError: (err) =>
      toast.error(err instanceof ApiError ? err.message : "Mise à jour impossible"),
  });

  function openEditor() {
    setAmount(centsToInput(quote.amountCents));
    setStatus(quote.status);
    setValidUntil(quote.validUntil ?? "");
    setNotes(quote.notes ?? "");
    setOpen(true);
  }

  if (!open) {
    return (
      <button type="button" className="btn btn-secondary text-xs" onClick={openEditor}>
        Modifier
      </button>
    );
  }

  return (
    <form
      className="mt-2 grid gap-2 md:grid-cols-2"
      onSubmit={(e) => {
        e.preventDefault();
        save.mutate();
      }}
    >
      <label className="space-y-1 text-xs">
        <span className="text-muted">Montant (MAD)</span>
        <input className={fieldClass} inputMode="decimal" value={amount} onChange={(e) => setAmount(e.target.value)} required />
      </label>
      <label className="space-y-1 text-xs">
        <span className="text-muted">Statut</span>
        <select className={fieldClass} value={status} onChange={(e) => setStatus(e.target.value as QuoteStatus)}>
          {QUOTE_STATUSES.map((s) => (
            <option key={s} value={s}>
              {s}
            </option>
          ))}
        </select>
      </label>
      <label className="space-y-1 text-xs">
        <span className="text-muted">Valide jusqu’au</span>
        <input className={fieldClass} type="date" value={validUntil} onChange={(e) => setValidUntil(e.target.value)} />
      </label>
      <label className="space-y-1 text-xs">
        <span className="text-muted">Notes</span>
        <input className={fieldClass} value={notes} onChange={(e) => setNotes(e.target.value)} />
      </label>
      <div className="flex gap-2 md:col-span-2">
        <button type="submit" className="btn btn-primary text-xs" disabled={save.isPending}>
          Enregistrer
        </button>
        <button type="button" className="btn btn-secondary text-xs" onClick={() => setOpen(false)}>
          Annuler
        </button>
      </div>
    </form>
  );
}

/** Contract: amount, status, signature date and notes. */
export function ContractEditor({
  accessToken,
  missionId,
  contract,
}: {
  accessToken: string;
  missionId: string;
  contract: CrmContract;
}) {
  const toast = useToast();
  const qc = useQueryClient();
  const [open, setOpen] = useState(false);
  const [amount, setAmount] = useState("");
  const [status, setStatus] = useState<ContractStatus>(contract.status);
  const [signedOn, setSignedOn] = useState("");
  const [notes, setNotes] = useState("");

  const save = useMutation({
    mutationFn: () => {
      const amountCents = parseAmountCents(amount);
      if (amountCents === null) throw new ApiError(400, "Montant invalide");
      return api.updateCrmContract(accessToken, contract.id, {
        amountCents,
        status,
        ...(signedOn ? { signedAt: new Date(`${signedOn}T00:00:00`).toISOString() } : {}),
        notes,
      });
    },
    onSuccess: () => {
      toast.success("Contrat mis à jour.");
      setOpen(false);
      void qc.invalidateQueries({ queryKey: queryKeys.crmMission(missionId) });
      void qc.invalidateQueries({ queryKey: ["crm-missions"] });
    },
    onError: (err) =>
      toast.error(err instanceof ApiError ? err.message : "Mise à jour impossible"),
  });

  function openEditor() {
    setAmount(centsToInput(contract.amountCents));
    setStatus(contract.status);
    setSignedOn(contract.signedAt ? contract.signedAt.slice(0, 10) : "");
    setNotes(contract.notes ?? "");
    setOpen(true);
  }

  if (!open) {
    return (
      <button type="button" className="btn btn-secondary text-xs" onClick={openEditor}>
        Modifier
      </button>
    );
  }

  return (
    <form
      className="mt-2 grid gap-2 md:grid-cols-2"
      onSubmit={(e) => {
        e.preventDefault();
        save.mutate();
      }}
    >
      <label className="space-y-1 text-xs">
        <span className="text-muted">Montant (MAD)</span>
        <input className={fieldClass} inputMode="decimal" value={amount} onChange={(e) => setAmount(e.target.value)} required />
      </label>
      <label className="space-y-1 text-xs">
        <span className="text-muted">Statut</span>
        <select className={fieldClass} value={status} onChange={(e) => setStatus(e.target.value as ContractStatus)}>
          {CONTRACT_STATUSES.map((s) => (
            <option key={s} value={s}>
              {s}
            </option>
          ))}
        </select>
      </label>
      <label className="space-y-1 text-xs">
        <span className="text-muted">Date de signature</span>
        <input className={fieldClass} type="date" value={signedOn} onChange={(e) => setSignedOn(e.target.value)} />
      </label>
      <label className="space-y-1 text-xs">
        <span className="text-muted">Notes</span>
        <input className={fieldClass} value={notes} onChange={(e) => setNotes(e.target.value)} />
      </label>
      <div className="flex gap-2 md:col-span-2">
        <button type="submit" className="btn btn-primary text-xs" disabled={save.isPending}>
          Enregistrer
        </button>
        <button type="button" className="btn btn-secondary text-xs" onClick={() => setOpen(false)}>
          Annuler
        </button>
      </div>
    </form>
  );
}
