import React, { useEffect, useState } from 'react';
import { LEGAL_DOCUMENTS, LegalDocKey } from '../types/taraqqub';
import { Modal } from './Modal';

interface LegalDocumentModalProps {
  docKey: LegalDocKey | null;
  onClose: () => void;
}

export const LegalDocumentModal: React.FC<LegalDocumentModalProps> = ({ docKey, onClose }) => {
  const [lines, setLines] = useState<string[]>([]);
  const [loading, setLoading] = useState(false);

  const meta = LEGAL_DOCUMENTS.find((d) => d.key === docKey);

  useEffect(() => {
    if (!docKey) return;
    let cancelled = false;
    setLoading(true);
    fetch(`/legal/${docKey}.md`)
      .then((res) => (res.ok ? res.text() : Promise.reject(new Error('missing'))))
      .then((text) => {
        if (!cancelled) setLines(text.split(/\r?\n/));
      })
      .catch(() => {
        if (!cancelled) setLines([]);
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [docKey]);

  if (!docKey || !meta) return null;

  return (
    <Modal
      open
      title={meta.title}
      onClose={onClose}
      actions={
        <button
          type="button"
          onClick={onClose}
          className="rounded-[4px] px-4 py-2 text-sm font-medium text-[var(--taraqqub-primary)] hover:bg-[var(--taraqqub-primary-soft)]"
        >
          إغلاق
        </button>
      }
    >
      <div className="max-h-[60vh] space-y-2 overflow-y-auto pl-1 text-sm leading-7">
        {loading ? (
          <p className="text-[var(--taraqqub-ink-muted)]">جارٍ تحميل الوثيقة…</p>
        ) : lines.length === 0 ? (
          <p className="text-[var(--taraqqub-danger)]">تعذّر تحميل الوثيقة. راجع صفحة المطور.</p>
        ) : (
          lines.map((line, idx) => {
            if (!line.trim() || line.startsWith('# ')) return null;
            if (line.startsWith('## ')) {
              return (
                <div key={idx} className="pt-3">
                  <div className="mb-2 h-px w-full bg-[var(--taraqqub-divider)]" />
                  <h4 className="text-sm font-semibold text-[var(--taraqqub-primary)]">
                    {line.slice(3)}
                  </h4>
                </div>
              );
            }
            return (
              <p key={idx} className="text-[var(--taraqqub-ink)]">
                {line}
              </p>
            );
          })
        )}
      </div>
    </Modal>
  );
};
