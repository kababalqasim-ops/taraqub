import React, { useEffect, useState } from 'react';
import {
  ArrowDown,
  ArrowUp,
  Eye,
  EyeOff,
  MoreVertical,
  Plus,
  Trash2,
} from 'lucide-react';
import type { QueueItem, QuestionWriteState } from '../types/taraqqub';
import { Modal } from '../components/Modal';

interface QueueScreenProps {
  queueItems: QueueItem[];
  activeIndex: number;
  privacyMaskEnabled: boolean;
  writeState: QuestionWriteState;
  onClearWriteError: () => void;
  onTogglePrivacyMask: (enabled: boolean) => void;
  onAddAnswer: (promptLabel: string, rawAnswers: string) => void;
  onAddBulkAnswers: (rawText: string, replaceExisting: boolean) => void;
  onUpdateAnswer: (item: QueueItem, promptLabel: string, rawAnswers: string) => void;
  onMoveItem: (item: QueueItem, moveUp: boolean) => void;
  onDeleteItem: (item: QueueItem) => void;
  onActivateItem: (index: number) => void;
}

export const QueueScreen: React.FC<QueueScreenProps> = ({
  queueItems,
  activeIndex,
  privacyMaskEnabled,
  writeState,
  onClearWriteError,
  onTogglePrivacyMask,
  onAddAnswer,
  onAddBulkAnswers,
  onUpdateAnswer,
  onMoveItem,
  onDeleteItem,
  onActivateItem,
}) => {
  const [editorOpen, setEditorOpen] = useState(false);
  const [bulkOpen, setBulkOpen] = useState(false);
  const [editing, setEditing] = useState<QueueItem | null>(null);
  const [deleting, setDeleting] = useState<QueueItem | null>(null);
  const [openMenuId, setOpenMenuId] = useState<string | null>(null);

  const [bulkText, setBulkText] = useState('');
  const [bulkReplace, setBulkReplace] = useState(false);
  const [lastCompleted, setLastCompleted] = useState(writeState.completed);

  useEffect(() => {
    if (writeState.completed !== lastCompleted) {
      setLastCompleted(writeState.completed);
      setEditorOpen(false);
      setBulkOpen(false);
      setBulkText('');
    }
  }, [writeState.completed, lastCompleted]);

  useEffect(() => {
    if (!openMenuId) return;
    const close = () => setOpenMenuId(null);
    window.addEventListener('click', close);
    return () => window.removeEventListener('click', close);
  }, [openMenuId]);

  const capacityPercent = Math.min(100, (queueItems.length / 40) * 100);

  return (
    <div className="mx-auto flex w-full max-w-4xl flex-col gap-4 px-5 py-6">
      <header className="space-y-3">
        <div className="flex items-center justify-between gap-3">
          <h1 className="text-2xl font-semibold text-[var(--taraqqub-ink)]">الإجابات</h1>
          <span className="text-sm font-medium text-[var(--taraqqub-ink-muted)] tabular-nums">
            {queueItems.length} / 40
          </span>
        </div>

        <div className="h-1.5 w-full overflow-hidden rounded-full bg-[var(--taraqqub-surface-alt)]">
          <div
            className="h-full bg-[var(--taraqqub-primary)] transition-all duration-200"
            style={{ width: `${capacityPercent}%` }}
          />
        </div>

        <div className="grid grid-cols-2 gap-2">
          <button
            type="button"
            disabled={queueItems.length >= 40 || writeState.busy}
            onClick={() => {
              onClearWriteError();
              setEditing(null);
              setEditorOpen(true);
            }}
            className="flex min-h-[48px] items-center justify-center gap-1.5 rounded-[4px] bg-[var(--taraqqub-primary)] px-4 py-2 text-sm font-semibold text-[var(--taraqqub-on-primary)] disabled:opacity-45"
          >
            <Plus className="h-4 w-4" />
            <span>إضافة</span>
          </button>
          <button
            type="button"
            disabled={writeState.busy}
            onClick={() => {
              onClearWriteError();
              setBulkOpen(true);
            }}
            className="min-h-[48px] rounded-[4px] border border-[var(--taraqqub-border)] bg-[var(--taraqqub-surface)] px-4 py-2 text-sm font-medium text-[var(--taraqqub-ink)] hover:bg-[var(--taraqqub-surface-alt)] disabled:opacity-45"
          >
            إدخال جماعي
          </button>
        </div>
      </header>

      <div className="flex items-center justify-between border-b border-[var(--taraqqub-divider)] py-3">
        <span className="text-sm font-medium text-[var(--taraqqub-ink)]">إخفاء الإجابات</span>
        <button
          type="button"
          role="switch"
          aria-checked={privacyMaskEnabled}
          aria-label="إخفاء الإجابات"
          onClick={() => onTogglePrivacyMask(!privacyMaskEnabled)}
          className={`relative h-7 w-12 rounded-full transition-colors ${
            privacyMaskEnabled ? 'bg-[var(--taraqqub-primary)]' : 'bg-[var(--taraqqub-border)]'
          }`}
        >
          <span
            className={`absolute top-0.5 h-6 w-6 rounded-full bg-[var(--taraqqub-surface)] shadow transition-transform ${
              privacyMaskEnabled ? 'left-0.5' : 'left-[22px]'
            }`}
          />
        </button>
      </div>

      {queueItems.length === 0 ? (
        <div className="space-y-1.5 py-10 text-center">
          <h2 className="text-lg font-semibold text-[var(--taraqqub-ink)]">جهّز إجابتك الأولى</h2>
          <p className="text-sm text-[var(--taraqqub-ink-muted)]">أضف الصيغ التي تقبلها في الجولة.</p>
        </div>
      ) : (
        <div className="space-y-2.5">
          {queueItems.map((item, index) => {
            const selected = activeIndex === index;
            return (
              <div
                key={item.id}
                className={`rounded-[4px] border px-3.5 py-3 transition-colors ${
                  selected
                    ? 'border-[var(--taraqqub-primary)] bg-[var(--taraqqub-primary-soft)] text-[var(--taraqqub-ink)]'
                    : 'border-[var(--taraqqub-divider)] bg-[var(--taraqqub-surface)] text-[var(--taraqqub-ink)]'
                }`}
              >
                <div className="flex items-center gap-3">
                  <span className="w-7 text-xl font-bold tabular-nums">{index + 1}</span>
                  <div className="min-w-0 flex-1">
                    <div className="text-sm font-semibold">
                      {selected ? 'الجولة الحالية' : `الجولة ${index + 1}`}
                    </div>
                    <div className="truncate text-xs text-[var(--taraqqub-ink-muted)]">
                      {privacyMaskEnabled
                        ? `${item.answers.length} صيغة مخفية`
                        : item.answers.join('  ·  ')}
                    </div>
                  </div>
                  <div className="relative" onClick={(e) => e.stopPropagation()}>
                    <button
                      type="button"
                      aria-label="خيارات الجولة"
                      onClick={() => setOpenMenuId(openMenuId === item.id ? null : item.id)}
                      className="flex h-10 w-10 items-center justify-center rounded-[4px] hover:bg-black/5 dark:hover:bg-white/10"
                    >
                      <MoreVertical className="h-5 w-5" />
                    </button>
                    {openMenuId === item.id && (
                      <div className="absolute left-0 top-11 z-20 min-w-[160px] rounded-[4px] border border-[var(--taraqqub-divider)] bg-[var(--taraqqub-surface)] py-1 shadow-lg">
                        <button
                          type="button"
                          disabled={index === 0}
                          onClick={() => {
                            setOpenMenuId(null);
                            onMoveItem(item, true);
                          }}
                          className="flex w-full items-center gap-2 px-3 py-2 text-right text-sm text-[var(--taraqqub-ink)] hover:bg-[var(--taraqqub-surface-alt)] disabled:opacity-40"
                        >
                          <ArrowUp className="h-4 w-4" />
                          <span>نقل لأعلى</span>
                        </button>
                        <button
                          type="button"
                          disabled={index === queueItems.length - 1}
                          onClick={() => {
                            setOpenMenuId(null);
                            onMoveItem(item, false);
                          }}
                          className="flex w-full items-center gap-2 px-3 py-2 text-right text-sm text-[var(--taraqqub-ink)] hover:bg-[var(--taraqqub-surface-alt)] disabled:opacity-40"
                        >
                          <ArrowDown className="h-4 w-4" />
                          <span>نقل لأسفل</span>
                        </button>
                        <button
                          type="button"
                          onClick={() => {
                            setOpenMenuId(null);
                            setDeleting(item);
                          }}
                          className="flex w-full items-center gap-2 px-3 py-2 text-right text-sm text-[var(--taraqqub-danger)] hover:bg-[var(--taraqqub-danger-soft)]"
                        >
                          <Trash2 className="h-4 w-4" />
                          <span>حذف الجولة</span>
                        </button>
                      </div>
                    )}
                  </div>
                </div>

                <div className="mt-2 flex items-center justify-between border-t border-[var(--taraqqub-divider)]/60 pt-2">
                  <button
                    type="button"
                    onClick={() => {
                      onClearWriteError();
                      setEditing(item);
                      setEditorOpen(true);
                    }}
                    className="rounded-[4px] px-2.5 py-1 text-xs font-medium text-[var(--taraqqub-primary)] hover:bg-black/5 dark:hover:bg-white/10"
                  >
                    تعديل
                  </button>
                  <button
                    type="button"
                    onClick={() => onActivateItem(index)}
                    className="rounded-[4px] px-2.5 py-1 text-xs font-semibold text-[var(--taraqqub-primary)] hover:bg-black/5 dark:hover:bg-white/10"
                  >
                    {selected ? 'فتح الجولة' : 'اختيار الجولة'}
                  </button>
                </div>
              </div>
            );
          })}
        </div>
      )}

      {editorOpen && (
        <QueueItemEditorModal
          initialItem={editing}
          defaultLabel={`الجولة ${queueItems.length + 1}`}
          maskByDefault={privacyMaskEnabled}
          error={writeState.error}
          onClose={() => setEditorOpen(false)}
          onSave={(label, rawAnswers) => {
            if (editing) onUpdateAnswer(editing, label, rawAnswers);
            else onAddAnswer(label, rawAnswers);
          }}
        />
      )}

      <Modal
        open={bulkOpen}
        title="إدخال جماعي"
        onClose={() => setBulkOpen(false)}
        actions={
          <>
            <button
              type="button"
              onClick={() => setBulkOpen(false)}
              className="rounded-[4px] px-4 py-2 text-sm font-medium text-[var(--taraqqub-ink-muted)] hover:bg-[var(--taraqqub-surface-alt)]"
            >
              إلغاء
            </button>
            <button
              type="button"
              disabled={!bulkText.trim()}
              onClick={() => onAddBulkAnswers(bulkText, bulkReplace)}
              className="rounded-[4px] bg-[var(--taraqqub-primary)] px-4 py-2 text-sm font-semibold text-[var(--taraqqub-on-primary)] disabled:opacity-45"
            >
              حفظ
            </button>
          </>
        }
      >
        <p className="text-xs leading-6 text-[var(--taraqqub-ink-muted)]">
          كل سطر يمثل جولة مستقلة. تُحفظ الفواصل والرموز كما هي (حتى 40 جولة).
        </p>
        <textarea
          rows={6}
          value={bulkText}
          onChange={(e) => setBulkText(e.target.value)}
          placeholder={'بغداد\nالبصرة\nأربيل'}
          className="w-full rounded-[4px] border border-[var(--taraqqub-border)] bg-[var(--taraqqub-surface)] px-3 py-2.5 text-sm text-[var(--taraqqub-ink)] outline-none focus:border-[var(--taraqqub-primary)]"
        />
        <label className="flex cursor-pointer items-center gap-2 text-sm text-[var(--taraqqub-ink)]">
          <input
            type="checkbox"
            checked={bulkReplace}
            onChange={(e) => setBulkReplace(e.target.checked)}
            className="h-4 w-4 accent-[var(--taraqqub-primary)]"
          />
          <span>استبدال الإجابات الحالية</span>
        </label>
        {writeState.error && <p className="text-xs text-[var(--taraqqub-danger)]">{writeState.error}</p>}
      </Modal>

      <Modal
        open={deleting !== null}
        title="حذف الجولة؟"
        onClose={() => setDeleting(null)}
        actions={
          <>
            <button
              type="button"
              onClick={() => setDeleting(null)}
              className="rounded-[4px] px-4 py-2 text-sm font-medium text-[var(--taraqqub-ink-muted)]"
            >
              إلغاء
            </button>
            <button
              type="button"
              onClick={() => {
                if (deleting) onDeleteItem(deleting);
                setDeleting(null);
              }}
              className="rounded-[4px] bg-[var(--taraqqub-danger)] px-4 py-2 text-sm font-semibold text-white"
            >
              حذف
            </button>
          </>
        }
      >
        <p className="text-sm text-[var(--taraqqub-ink-muted)]">سيتم حذف هذه الجولة من الطابور.</p>
      </Modal>
    </div>
  );
};

interface EditorProps {
  initialItem: QueueItem | null;
  defaultLabel: string;
  maskByDefault: boolean;
  error: string | null;
  onClose: () => void;
  onSave: (label: string, rawAnswers: string) => void;
}

const QueueItemEditorModal: React.FC<EditorProps> = ({
  initialItem,
  defaultLabel,
  maskByDefault,
  error,
  onClose,
  onSave,
}) => {
  const [variants, setVariants] = useState<string[]>(() =>
    initialItem && initialItem.answers.length > 0 ? initialItem.answers.slice(0, 10) : ['']
  );
  const [masked, setMasked] = useState(maskByDefault);

  const updateAt = (index: number, value: string) => {
    const clean = value.replace(/[\r\n]/g, ' ');
    setVariants((prev) => prev.map((v, i) => (i === index ? clean : v)));
  };

  return (
    <Modal
      open
      title={initialItem ? 'تعديل الإجابات' : 'إعداد الإجابات'}
      onClose={onClose}
      actions={
        <>
          <button
            type="button"
            onClick={onClose}
            className="rounded-[4px] px-4 py-2 text-sm font-medium text-[var(--taraqqub-ink-muted)]"
          >
            إلغاء
          </button>
          <button
            type="button"
            disabled={!variants.some((v) => v.trim().length > 0)}
            onClick={() => onSave(initialItem?.promptLabel || defaultLabel, variants.join('\n'))}
            className="rounded-[4px] bg-[var(--taraqqub-primary)] px-4 py-2 text-sm font-semibold text-[var(--taraqqub-on-primary)] disabled:opacity-45"
          >
            حفظ
          </button>
        </>
      }
    >
      <div className="flex items-center justify-between">
        <span className="text-sm font-medium text-[var(--taraqqub-ink)]">الصيغ المقبولة</span>
        <button
          type="button"
          onClick={() => setMasked((m) => !m)}
          aria-label="إظهار أو إخفاء الإجابات"
          className="flex h-9 w-9 items-center justify-center rounded-[4px] text-[var(--taraqqub-primary)] hover:bg-[var(--taraqqub-primary-soft)]"
        >
          {masked ? <Eye className="h-4 w-4" /> : <EyeOff className="h-4 w-4" />}
        </button>
      </div>

      <div className="max-h-[50vh] space-y-2 overflow-y-auto">
        {variants.map((val, idx) => (
          <div key={idx} className="flex items-center gap-2">
            <input
              type={masked ? 'password' : 'text'}
              value={val}
              onChange={(e) => updateAt(idx, e.target.value)}
              placeholder={`صيغة ${idx + 1}`}
              className="min-w-0 flex-1 rounded-[4px] border border-[var(--taraqqub-border)] bg-[var(--taraqqub-surface)] px-3 py-2 text-sm text-[var(--taraqqub-ink)] outline-none focus:border-[var(--taraqqub-primary)]"
            />
            {variants.length > 1 && (
              <button
                type="button"
                onClick={() => setVariants((prev) => prev.filter((_, i) => i !== idx))}
                className="px-2 py-1 text-xs font-medium text-[var(--taraqqub-danger)]"
              >
                حذف
              </button>
            )}
          </div>
        ))}
      </div>

      <button
        type="button"
        disabled={variants.length >= 10}
        onClick={() => setVariants((prev) => [...prev, ''])}
        className="flex items-center gap-1.5 text-xs font-medium text-[var(--taraqqub-primary)] hover:underline disabled:opacity-40"
      >
        <Plus className="h-4 w-4" />
        <span>إضافة صيغة مقبولة أخرى</span>
      </button>

      <p className="text-xs text-[var(--taraqqub-ink-muted)]">
        حتى 20 كلمة لكل صيغة. تقبل الحروف والأرقام والرموز.
      </p>
      {error && <p className="text-xs text-[var(--taraqqub-danger)]">{error}</p>}
    </Modal>
  );
};
