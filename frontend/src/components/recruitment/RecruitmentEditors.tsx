"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";

import { useToast } from "@/context/ToastContext";
import * as api from "@/lib/api";
import { ApiError } from "@/lib/api";
import { queryKeys } from "@/lib/query-keys";
import type { Pole, RecruitmentEntry } from "@/lib/types";

const fieldClass = "input-field text-sm";

/** ISO instant -> value accepted by <input type="datetime-local"> (local time). */
function toDateTimeLocal(iso: string | null): string {
  if (!iso) return "";
  const d = new Date(iso);
  const local = new Date(d.getTime() - d.getTimezoneOffset() * 60_000);
  return local.toISOString().slice(0, 16);
}

/** Pole: rename, edit description, activate/deactivate. */
export function PoleEditor({ accessToken, pole }: { accessToken: string; pole: Pole }) {
  const toast = useToast();
  const qc = useQueryClient();
  const [open, setOpen] = useState(false);
  const [name, setName] = useState("");
  const [description, setDescription] = useState("");

  const save = useMutation({
    mutationFn: (patch: { name?: string; description?: string; active?: boolean }) =>
      api.updatePole(accessToken, pole.id, patch),
    onSuccess: (_data, patch) => {
      toast.success(patch.active === undefined ? "Pôle mis à jour." : patch.active ? "Pôle activé." : "Pôle désactivé.");
      setOpen(false);
      void qc.invalidateQueries({ queryKey: ["recruitment-poles"] });
      void qc.invalidateQueries({ queryKey: queryKeys.recruitmentPipeline });
    },
    onError: (err) =>
      toast.error(err instanceof ApiError ? err.message : "Mise à jour impossible"),
  });

  return (
    <li className="flex flex-col gap-2 text-sm">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <span className="font-medium text-ink">
          {pole.name}
          {!pole.active ? <span className="ml-1 text-xs text-muted">(inactif)</span> : null}
        </span>
        <div className="flex gap-2">
          <button
            type="button"
            className="btn btn-secondary text-xs"
            disabled={save.isPending}
            onClick={() => save.mutate({ active: !pole.active })}
          >
            {pole.active ? "Désactiver" : "Activer"}
          </button>
          {!open ? (
            <button
              type="button"
              className="btn btn-secondary text-xs"
              onClick={() => {
                setName(pole.name);
                setDescription(pole.description ?? "");
                setOpen(true);
              }}
            >
              Modifier
            </button>
          ) : null}
        </div>
      </div>
      {open ? (
        <form
          className="grid gap-2 md:grid-cols-2"
          onSubmit={(e) => {
            e.preventDefault();
            if (name.trim()) save.mutate({ name: name.trim(), description });
          }}
        >
          <label className="space-y-1 text-xs">
            <span className="text-muted">Nom</span>
            <input className={fieldClass} value={name} onChange={(e) => setName(e.target.value)} required />
          </label>
          <label className="space-y-1 text-xs">
            <span className="text-muted">Description</span>
            <input className={fieldClass} value={description} onChange={(e) => setDescription(e.target.value)} />
          </label>
          <div className="flex gap-2 md:col-span-2">
            <button type="submit" className="btn btn-primary text-xs" disabled={save.isPending || !name.trim()}>
              Enregistrer
            </button>
            <button type="button" className="btn btn-secondary text-xs" onClick={() => setOpen(false)}>
              Annuler
            </button>
          </div>
        </form>
      ) : null}
    </li>
  );
}

/** Pipeline entry: interview date and recruiter notes. */
export function RecruitmentDetailsEditor({
  accessToken,
  entry,
}: {
  accessToken: string;
  entry: RecruitmentEntry;
}) {
  const toast = useToast();
  const qc = useQueryClient();
  const [open, setOpen] = useState(false);
  const [interviewAt, setInterviewAt] = useState("");
  const [notes, setNotes] = useState("");

  const save = useMutation({
    mutationFn: () =>
      api.updateRecruitmentEntry(accessToken, entry.id, {
        notes,
        // The API keeps the previous interview date when this is omitted.
        ...(interviewAt ? { interviewAt: new Date(interviewAt).toISOString() } : {}),
      }),
    onSuccess: () => {
      toast.success("Fiche candidat mise à jour.");
      setOpen(false);
      void qc.invalidateQueries({ queryKey: queryKeys.recruitmentPipeline });
    },
    onError: (err) =>
      toast.error(err instanceof ApiError ? err.message : "Mise à jour impossible"),
  });

  if (!open) {
    return (
      <div className="flex flex-col gap-1">
        {entry.interviewAt ? (
          <p className="text-xs text-muted">Entretien : {new Date(entry.interviewAt).toLocaleString("fr-FR")}</p>
        ) : null}
        {entry.notes ? <p className="line-clamp-3 text-xs text-muted">{entry.notes}</p> : null}
        <button
          type="button"
          className="btn btn-secondary self-start text-xs"
          onClick={() => {
            setInterviewAt(toDateTimeLocal(entry.interviewAt));
            setNotes(entry.notes ?? "");
            setOpen(true);
          }}
        >
          Entretien & notes
        </button>
      </div>
    );
  }

  return (
    <form
      className="space-y-2"
      onSubmit={(e) => {
        e.preventDefault();
        save.mutate();
      }}
    >
      <label className="block space-y-1 text-xs">
        <span className="text-muted">Date d’entretien</span>
        <input
          className={fieldClass}
          type="datetime-local"
          value={interviewAt}
          onChange={(e) => setInterviewAt(e.target.value)}
        />
      </label>
      <label className="block space-y-1 text-xs">
        <span className="text-muted">Notes</span>
        <textarea className={fieldClass} rows={3} value={notes} onChange={(e) => setNotes(e.target.value)} />
      </label>
      <div className="flex gap-2">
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
