import {
  ArrowBackIcon,
  CodeIcon,
  DescriptionIcon,
  PrivacyIcon,
  TimerIcon,
} from '../components/Icons.tsx';
import { useI18n } from '../i18n/index.tsx';

const GITHUB_REPO_URL = 'https://github.com/sergiovlezh/interval-timer';
const GITHUB_PAGES_URL = 'https://sergiovlezh.github.io/interval-timer';
const PRIVACY_POLICY_URL = `${GITHUB_PAGES_URL}/privacy.html`;
const TERMS_OF_USE_URL = `${GITHUB_PAGES_URL}/terms.html`;

interface AboutScreenProps {
  onBack: () => void;
}

export function AboutScreen({ onBack }: AboutScreenProps) {
  const { t } = useI18n();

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
        <h1 className="text-2xl font-normal text-on-surface">{t('menu_about_title')}</h1>
      </header>

      <div className="pb-safe flex flex-1 flex-col gap-3 px-4 pb-8 pt-2">
        <div className="flex items-center gap-4 rounded-3xl bg-surface-container p-4">
          <span className="flex h-14 w-14 shrink-0 items-center justify-center rounded-2xl bg-primary-container text-on-primary-container">
            <TimerIcon className="h-7 w-7" />
          </span>
          <div className="flex flex-col gap-0.5">
            <p className="text-xl font-semibold text-on-surface">{t('app_name')}</p>
            <p className="text-xs font-medium text-primary">
              {t('menu_version_badge', __APP_VERSION__)}
            </p>
            <p className="text-sm text-on-surface-variant">{t('about_tagline')}</p>
          </div>
        </div>

        <InfoCard title={t('about_privacy_title')} body={t('about_privacy_body')} />
        <InfoCard title={t('about_tech_title')} body={t('about_tech_body')} />
        <InfoCard title={t('about_health_title')} body={t('about_health_body')} />

        <div className="mt-1 flex flex-col gap-2.5">
          <a
            href={PRIVACY_POLICY_URL}
            target="_blank"
            rel="noopener noreferrer"
            className="flex min-h-[52px] w-full items-center justify-center gap-2 rounded-full border border-outline-variant text-sm font-semibold text-primary transition-colors hover:bg-primary/10"
          >
            <PrivacyIcon className="h-5 w-5" />
            <span>{t('about_open_privacy_policy')}</span>
          </a>

          <a
            href={TERMS_OF_USE_URL}
            target="_blank"
            rel="noopener noreferrer"
            className="flex min-h-[52px] w-full items-center justify-center gap-2 rounded-full border border-outline-variant text-sm font-semibold text-primary transition-colors hover:bg-primary/10"
          >
            <DescriptionIcon className="h-5 w-5" />
            <span>{t('about_open_terms')}</span>
          </a>

          <a
            href={GITHUB_REPO_URL}
            target="_blank"
            rel="noopener noreferrer"
            className="flex min-h-[52px] w-full items-center justify-center gap-2 rounded-full bg-primary-container text-sm font-semibold text-on-primary-container transition-opacity hover:opacity-95"
          >
            <CodeIcon className="h-5 w-5" />
            <span>{t('about_open_github')}</span>
          </a>
        </div>
      </div>
    </div>
  );
}

function InfoCard({ title, body }: { title: string; body: string }) {
  return (
    <section className="flex flex-col gap-1.5 rounded-3xl bg-surface-container p-4">
      <h2 className="text-base font-semibold text-on-surface">{title}</h2>
      <p className="text-sm leading-relaxed text-on-surface-variant">{body}</p>
    </section>
  );
}
