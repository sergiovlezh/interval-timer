import { useId } from 'react';
import { useI18n } from '../i18n/index.tsx';
import { AddIcon, IosShareIcon } from './Icons.tsx';
import { ModalDialog } from './ModalDialog.tsx';

interface InstallIosModalProps {
  open: boolean;
  onDismiss: () => void;
}

export function InstallIosModal({ open, onDismiss }: InstallIosModalProps) {
  const { t } = useI18n();
  const titleId = useId();

  return (
    <ModalDialog open={open} onClose={onDismiss} ariaLabelledBy={titleId}>
      <div className="flex flex-col gap-4 p-6">
        <div className="flex flex-col gap-1.5">
          <h1 id={titleId} className="text-xl font-semibold text-on-surface">
            {t('install_ios_title')}
          </h1>
          <p className="text-sm text-on-surface-variant">{t('install_ios_intro')}</p>
        </div>

        <ol className="flex flex-col gap-3">
          <li className="flex items-center gap-3 rounded-2xl bg-surface-container p-3.5">
            <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-primary-container text-on-primary-container">
              <IosShareIcon className="h-5 w-5" />
            </span>
            <p className="text-sm text-on-surface">
              <strong className="mr-1 font-semibold">1.</strong>
              {t('install_ios_step1')}
            </p>
          </li>
          <li className="flex items-center gap-3 rounded-2xl bg-surface-container p-3.5">
            <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-primary-container text-on-primary-container">
              <AddIcon className="h-5 w-5" />
            </span>
            <p className="text-sm text-on-surface">
              <strong className="mr-1 font-semibold">2.</strong>
              {t('install_ios_step2')}
            </p>
          </li>
        </ol>

        <div className="flex justify-end pt-1">
          <button
            type="button"
            autoFocus
            onClick={onDismiss}
            className="min-h-12 rounded-full bg-primary-container px-6 text-sm font-semibold text-on-primary-container"
          >
            {t('action_done')}
          </button>
        </div>
      </div>
    </ModalDialog>
  );
}
