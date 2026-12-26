import { useState } from 'react';
import { ArrowBackIcon, ExpandLessIcon, ExpandMoreIcon } from '../components/Icons.tsx';
import { useI18n } from '../i18n/index.tsx';

interface FaqScreenProps {
  onBack: () => void;
}

export function FaqScreen({ onBack }: FaqScreenProps) {
  const { t } = useI18n();
  const [expandedIndex, setExpandedIndex] = useState<number>(0);

  const items = [
    { q: t('faq_q1'), a: t('faq_a1') },
    { q: t('faq_q2'), a: t('faq_a2') },
    { q: t('faq_q3'), a: t('faq_a3') },
    { q: t('faq_q4'), a: t('faq_a4') },
    { q: t('faq_q5'), a: t('faq_a5') },
    { q: t('faq_q6'), a: t('faq_a6') },
    { q: t('faq_q7'), a: t('faq_a7') },
    { q: t('faq_q8'), a: t('faq_a8') },
  ];

  return (
    <div className="flex flex-1 flex-col">
      <header className="pt-safe sticky top-0 z-10 flex min-h-16 items-center gap-1 bg-background px-2">
        <button
          type="button"
          aria-label={t('action_back')}
          onClick={onBack}
          className="flex h-12 w-12 items-center justify-center rounded-full text-on-surface hover:bg-surface-container"
        >
          <ArrowBackIcon className="h-6 w-6" />
        </button>
        <h1 className="text-2xl font-normal text-on-surface">{t('menu_faq_title')}</h1>
      </header>

      <div className="pb-safe flex flex-1 flex-col gap-3 px-4 pb-8 pt-2">
        {items.map((item, idx) => {
          const expanded = expandedIndex === idx;
          return (
            <section key={item.q} className="overflow-hidden rounded-3xl bg-surface-container">
              <button
                type="button"
                aria-expanded={expanded}
                onClick={() => setExpandedIndex(expanded ? -1 : idx)}
                className="flex w-full items-center justify-between gap-2 p-4 text-left"
              >
                <span className="flex-1 text-base font-semibold text-on-surface">{item.q}</span>
                {expanded ? (
                  <ExpandLessIcon className="h-5 w-5 shrink-0 text-on-surface-variant" />
                ) : (
                  <ExpandMoreIcon className="h-5 w-5 shrink-0 text-on-surface-variant" />
                )}
              </button>
              {expanded ? (
                <p className="px-4 pb-4 text-sm leading-relaxed text-on-surface-variant">
                  {item.a}
                </p>
              ) : null}
            </section>
          );
        })}
      </div>
    </div>
  );
}
