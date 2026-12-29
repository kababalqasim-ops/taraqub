import React, { useEffect } from 'react';

interface ModalProps {
  open: boolean;
  title: string;
  onClose: () => void;
  children: React.ReactNode;
  actions?: React.ReactNode;
  maxWidthClass?: string;
}

export const Modal: React.FC<ModalProps> = ({
  open,
  title,
  onClose,
  children,
  actions,
  maxWidthClass = 'max-w-lg',
}) => {
  useEffect(() => {
    if (!open) return;
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose();
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [open, onClose]);

  if (!open) return null;

  return (
    <div
      className="fixed inset-0 z-40 flex items-center justify-center bg-[#08131d]/65 p-4 backdrop-blur-[2px]"
      onClick={onClose}
      role="dialog"
      aria-modal="true"
      aria-label={title}
    >
      <div
        className={`animate-fade-in w-full ${maxWidthClass} rounded-[6px] border border-[var(--taraqqub-divider)] bg-[var(--taraqqub-surface)] p-5 text-[var(--taraqqub-ink)] shadow-xl`}
        onClick={(e) => e.stopPropagation()}
      >
        <h3 className="mb-3 text-lg font-semibold text-[var(--taraqqub-ink)]">{title}</h3>
        <div className="space-y-3">{children}</div>
        {actions && <div className="mt-5 flex flex-wrap items-center justify-end gap-2">{actions}</div>}
      </div>
    </div>
  );
};
