import { useEffect, useRef, type ReactNode } from "react";

interface ConfirmDialogProps {
    title: string;
    children: ReactNode;
    confirmLabel: string;
    cancelLabel: string;
    /** Couleur du bouton de confirmation. */
    tone?: "danger" | "primary";
    busy: boolean;
    error?: string | null;
    onConfirm: () => void;
    onClose: () => void;
}

/** Petite fenêtre qui demande confirmation avant une action définitive. */
export default function ConfirmDialog({ title, children, confirmLabel, cancelLabel, tone = "danger", busy, error, onConfirm, onClose }: ConfirmDialogProps) {
    const dialogRef = useRef<HTMLDialogElement>(null);

    useEffect(() => {
        const dialog = dialogRef.current;
        if (dialog && !dialog.open) dialog.showModal();
        return () => dialog?.close();
    }, []);

    return (
        <dialog ref={dialogRef} className="dialog" aria-labelledby="dialog-title"
                onCancel={(event) => { event.preventDefault(); if (!busy) onClose(); }}>
            <h2 id="dialog-title" className="heading">{title}</h2>
            {children}
            {error && <p className="alert alert-error" role="alert">{error}</p>}
            <div className="row">
                <button type="button" className="btn btn-line" onClick={onClose} disabled={busy}>{cancelLabel}</button>
                <button type="button" className={tone === "danger" ? "btn btn-danger" : "btn"} onClick={onConfirm} disabled={busy}>{confirmLabel}</button>
            </div>
        </dialog>
    );
}
