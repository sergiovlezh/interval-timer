import { useState } from 'react';
import {
  ChevronRightIcon,
  DownloadIcon,
  HelpIcon,
  LibraryIcon,
  SettingsIcon,
  TimerIcon,
} from '../components/Icons.tsx';
import { InstallIosModal } from '../components/InstallIosModal.tsx';
import { useApp } from '../context/AppContext.tsx';
import { useI18n } from '../i18n/index.tsx';

interface MenuScreenProps {
  onLibraryClick: () => void;
  onSettingsClick: () => void;
  onFaqClick: () => void;
  onAboutClick: () => void;
}

export function MenuScreen({
  onLibraryClick,
  onSettingsClick,
  onFaqClick,
  onAboutClick,
}: MenuScreenProps) {
  const { t } = useI18n();
  const { pwaInstall } = useApp();
  const [showIosGuide, setShowIosGuide] = useState(false);

  const showInstallCard =
    !pwaInstall.isStandalone && (pwaInstall.canPromptInstall || pwaInstall.isIosSafari);

  const handleInstallClick = () => {
    if (pwaInstall.canPromptInstall) {
      void pwaInstall.promptInstall();
    } else if (pwaInstall.isIosSafari) {
      setShowIosGuide(true);
    }
  };

  return (
    <div className="flex flex-1 flex-col">
      <header className="pt-safe sticky top-0 z-10 flex min-h-16 items-center bg-background px-4">
        <h1 className="text-2xl font-normal text-on-surface">{t('tab_menu')}</h1>
      </header>

      <div className="flex flex-1 flex-col gap-3 px-4 pb-8 pt-2">
        {/* App Header Card -> About */}
        <button
          type="button"
          onClick={onAboutClick}
          className="flex w-full items-center gap-4 rounded-3xl bg-surface-container p-4 text-left transition-colors hover:bg-surface-container-high"
        >
          <span className="flex h-12 w-12 shrink-0 items-center justify-center rounded-full bg-primary-container text-on-primary-container">
            <TimerIcon className="h-6 w-6" />
          </span>
          <div className="min-w-0 flex-1">
            <p className="text-lg font-semibold text-on-surface">{t('app_name')}</p>
            <p className="text-xs font-medium text-on-surface-variant">
              {t('menu_version_badge', __APP_VERSION__)}
            </p>
          </div>
          <ChevronRightIcon className="h-5 w-5 shrink-0 text-on-surface-variant" />
        </button>

        {/* Conditional Install App Card (hidden when already installed in standalone mode) */}
        {showInstallCard ? (
          <MenuHubCard
            icon={<DownloadIcon className="h-5 w-5" />}
            iconClasses="bg-primary-container text-on-primary-container"
            title={t('menu_install_title')}
            subtitle={t('menu_install_subtitle')}
            onClick={handleInstallClick}
          />
        ) : null}

        <MenuHubCard
          icon={<LibraryIcon className="h-5 w-5" />}
          iconClasses="bg-primary-container text-on-primary-container"
          title={t('menu_library_title')}
          subtitle={t('menu_library_subtitle')}
          onClick={onLibraryClick}
        />

        <MenuHubCard
          icon={<SettingsIcon className="h-5 w-5" />}
          iconClasses="bg-primary-container text-on-primary-container"
          title={t('menu_settings_title')}
          subtitle={t('menu_settings_subtitle')}
          onClick={onSettingsClick}
        />

        <MenuHubCard
          icon={<HelpIcon className="h-5 w-5" />}
          iconClasses="bg-surface-container-high text-on-surface"
          title={t('menu_faq_title')}
          subtitle={t('menu_faq_subtitle')}
          onClick={onFaqClick}
        />
      </div>

      <InstallIosModal open={showIosGuide} onDismiss={() => setShowIosGuide(false)} />
    </div>
  );
}

function MenuHubCard({
  icon,
  iconClasses,
  title,
  subtitle,
  onClick,
}: {
  icon: React.ReactNode;
  iconClasses: string;
  title: string;
  subtitle: string;
  onClick: () => void;
}) {
  return (
    <button
      type="button"
      onClick={onClick}
      className="flex w-full items-center gap-4 rounded-3xl bg-surface-container p-4 text-left transition-colors hover:bg-surface-container-high"
    >
      <span className={`flex h-11 w-11 shrink-0 items-center justify-center rounded-full ${iconClasses}`}>
        {icon}
      </span>
      <div className="min-w-0 flex-1">
        <p className="text-base font-semibold text-on-surface">{title}</p>
        <p className="text-sm text-on-surface-variant">{subtitle}</p>
      </div>
      <ChevronRightIcon className="h-5 w-5 shrink-0 text-on-surface-variant" />
    </button>
  );
}
