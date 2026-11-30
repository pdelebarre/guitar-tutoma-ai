interface ConfirmDialogProps {
  message: string;
  onConfirm: () => void;
  onCancel: () => void;
  /** CSS block name of the owning component, e.g. "comment-panel". */
  classPrefix: string;
  confirmLabel?: string;
}

/** Modal yes/no question used before deleting something. */
export default function ConfirmDialog({
  message,
  onConfirm,
  onCancel,
  classPrefix,
  confirmLabel = 'Delete',
}: ConfirmDialogProps) {
  return (
    <div className={`${classPrefix}__confirm-overlay`} role="dialog" aria-modal="true" aria-label="Confirm deletion">
      <div className={`${classPrefix}__confirm-dialog`}>
        <p className={`${classPrefix}__confirm-message`}>{message}</p>
        <div className={`${classPrefix}__confirm-actions`}>
          <button className="btn btn--danger" onClick={onConfirm} type="button">
            {confirmLabel}
          </button>
          <button className="btn" onClick={onCancel} type="button">
            Cancel
          </button>
        </div>
      </div>
    </div>
  );
}
