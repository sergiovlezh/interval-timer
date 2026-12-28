import { useEffect, useId, useState } from 'react';
import {
  ArrowBackIcon,
  CheckIcon,
  ChevronRightIcon,
  LanguageIcon,
} from '../components/Icons.tsx';
import { ModalDialog } from '../components/ModalDialog.tsx';
import { useApp } from '../context/AppContext.tsx';
import type {
  AccentPalette,
  AlertSoundStyle,
  AlertVolume,
  AppLanguage,
  BaseTheme,
  CenterTapAction,
} from '../domain/models.ts';
import { useI18n } from '../i18n/index.tsx';
import { supportsVibration } from '../services/feedbackManager.ts';
import { supportsWakeLock } from '../services/sessionController.ts';

interface SettingsScreenProps {
  onBack: () => void;
}

export function SettingsScreen({ onBack }: SettingsScreenProps) {
  const { t, language, setLanguage } = useI18n();
  const { settings, updateSettings, feedbackManager } = useApp();
  const [showLanguageDialog, setShowLanguageDialog] = useState(false);
  const langTitleId = useId();

  const canVibrate = supportsVibration();
  const canWakeLock = supportsWakeLock();

  const [systemPrefersDark, setSystemPrefersDark] = useState(() =>
    typeof window !== 'undefined' && typeof window.matchMedia === 'function'
      ? window.matchMedia('(prefers-color-scheme: dark)').matches
      : true,
  );
  useEffect(() => {
    if (typeof window === 'undefined' || typeof window.matchMedia !== 'function') return;
    const mq = window.matchMedia('(prefers-color-scheme: dark)');
    const onChange = () => setSystemPrefersDark(mq.matches);
    mq.addEventListener('change', onChange);
    return () => mq.removeEventListener('change', onChange);
  }, []);
  const isDark =
    settings.baseTheme === 'OLED_BLACK' ||
    (settings.baseTheme === 'SYSTEM' && systemPrefersDark);

  const tapOptions: Array<{ value: CenterTapAction; label: string }> = [
    { value: 'PAUSE_RESUME', label: t('settings_tap_pause') },
    { value: 'NEXT_INTERVAL', label: t('settings_tap_next') },
    { value: 'NONE', label: t('settings_tap_none') },
  ];

  const themeOptions: Array<{ value: BaseTheme; label: string }> = [
    { value: 'OLED_BLACK', label: t('settings_theme_oled') },
    { value: 'LIGHT', label: t('settings_theme_light') },
    { value: 'SYSTEM', label: t('settings_theme_system') },
  ];

  const paletteOptions: Array<{
    value: AccentPalette;
    swatch: string;
    checkColor: string;
    label: string;
  }> = isDark
    ? [
        { value: 'MINT_TEAL', swatch: '#00D2B8', checkColor: '#001F1A', label: t('palette_mint_teal') },
        { value: 'ELECTRIC_CORAL', swatch: '#FF8A80', checkColor: '#4A0005', label: t('palette_coral') },
        { value: 'COBALT_BLUE', swatch: '#7CC8FF', checkColor: '#001E2F', label: t('palette_cobalt') },
        { value: 'AMBER_GOLD', swatch: '#FFB951', checkColor: '#291800', label: t('palette_amber') },
        { value: 'MONOCHROME_WHITE', swatch: '#E2E2E5', checkColor: '#121416', label: t('palette_mono') },
      ]
    : [
        { value: 'MINT_TEAL', swatch: '#006B5D', checkColor: '#FFFFFF', label: t('palette_mint_teal') },
        { value: 'ELECTRIC_CORAL', swatch: '#B3261E', checkColor: '#FFFFFF', label: t('palette_coral') },
        { value: 'COBALT_BLUE', swatch: '#006492', checkColor: '#FFFFFF', label: t('palette_cobalt') },
        { value: 'AMBER_GOLD', swatch: '#825500', checkColor: '#FFFFFF', label: t('palette_amber') },
        { value: 'MONOCHROME_WHITE', swatch: '#1A1C1E', checkColor: '#FFFFFF', label: t('palette_mono') },
      ];

  const volumeOptions: Array<{ value: AlertVolume; label: string }> = [
    { value: 'MUTE', label: t('volume_mute') },
    { value: 'LOW', label: t('volume_low') },
    { value: 'NORMAL', label: t('volume_normal') },
    { value: 'LOUD', label: t('volume_loud') },
    { value: 'EXTRA_LOUD', label: t('volume_extra_loud') },
  ];

  const soundOptions: Array<{ value: AlertSoundStyle; label: string }> = [
    { value: 'CRISP_BELL', label: t('sound_crisp_bell') },
    { value: 'SOFT_CHIME', label: t('sound_soft_chime') },
    { value: 'DIGITAL_BEEP', label: t('sound_digital_beep') },
  ];

  const languageOptions: Array<{ value: AppLanguage; label: string }> = [
    { value: 'system', label: t('settings_language_system') },
    { value: 'en', label: 'English' },
    { value: 'es', label: 'Español' },
  ];

  const activeLanguageLabel =
    languageOptions.find((opt) => opt.value === language)?.label ??
    t('settings_language_system');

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
        <h1 className="text-2xl font-normal text-on-surface">{t('menu_settings_title')}</h1>
      </header>

      <div className="pb-safe flex flex-1 flex-col gap-4 px-4 pb-8 pt-2">
        {/* Section 1: Active Player Controls */}
        <SectionCard title={t('settings_section_controls')}>
          <div className="flex flex-col gap-2">
            <span className="text-sm font-semibold text-on-surface">
              {t('settings_center_tap_title')}
            </span>
            <SegmentedGroup
              options={tapOptions}
              value={settings.centerTapAction}
              onChange={(centerTapAction) => updateSettings({ centerTapAction })}
            />
          </div>

          <hr className="border-surface-container-high" />

          <span className="text-xs font-medium text-on-surface-variant">
            {t('settings_visible_buttons')}
          </span>
          <SwitchRow
            label={t('settings_show_prev_next')}
            checked={settings.showPrevNextButtons}
            onChange={(showPrevNextButtons) => updateSettings({ showPrevNextButtons })}
          />
          <SwitchRow
            label={t('settings_show_stop')}
            checked={settings.showStopButton}
            onChange={(showStopButton) => updateSettings({ showStopButton })}
          />
          <SwitchRow
            label={t('settings_show_restart')}
            checked={settings.showRestartButton}
            onChange={(showRestartButton) => updateSettings({ showRestartButton })}
          />
        </SectionCard>

        {/* Section 2: Appearance & Color Palettes */}
        <SectionCard title={t('settings_section_appearance')}>
          <div className="flex flex-col gap-2">
            <span className="text-xs font-medium text-on-surface-variant">
              {t('settings_base_theme')}
            </span>
            <SegmentedGroup
              options={themeOptions}
              value={settings.baseTheme}
              onChange={(baseTheme) => updateSettings({ baseTheme })}
            />
          </div>

          <div className="flex flex-col gap-2.5">
            <span className="text-xs font-medium text-on-surface-variant">
              {t('settings_accent_palette')}
            </span>
            <div className="flex items-center justify-between gap-2">
              {paletteOptions.map((opt) => {
                const selected = settings.accentPalette === opt.value;
                return (
                  <button
                    key={opt.value}
                    type="button"
                    aria-label={opt.label}
                    aria-pressed={selected}
                    onClick={() => updateSettings({ accentPalette: opt.value })}
                    style={{ backgroundColor: opt.swatch }}
                    className={`flex h-11 w-11 items-center justify-center rounded-full transition-transform active:scale-95 ${
                      selected ? 'ring-3 ring-on-surface' : ''
                    }`}
                  >
                    {selected ? (
                      <CheckIcon className="h-5 w-5" style={{ color: opt.checkColor }} />
                    ) : null}
                  </button>
                );
              })}
            </div>
          </div>

          <hr className="border-surface-container-high" />

          <SwitchRow
            label={t('settings_compact_timer_builder')}
            description={t('settings_compact_timer_builder_subtitle')}
            checked={settings.compactTimerBuilder}
            onChange={(compactTimerBuilder) => updateSettings({ compactTimerBuilder })}
          />
        </SectionCard>

        {/* Section 3: Sound & Haptics (Audio Ducking omitted on Web; Vibration feature-detected) */}
        <SectionCard title={t('settings_section_sound')}>
          <SwitchRow
            label={t('settings_countdown_beeps')}
            checked={settings.countdownBeepsEnabled}
            onChange={(countdownBeepsEnabled) => updateSettings({ countdownBeepsEnabled })}
          />

          {canVibrate ? (
            <SwitchRow
              label={t('settings_vibration')}
              checked={settings.vibrationEnabled}
              onChange={(vibrationEnabled) => {
                updateSettings({ vibrationEnabled });
                if (vibrationEnabled) feedbackManager.vibratePhaseChange();
              }}
            />
          ) : null}

          <div className="flex flex-col gap-2">
            <span className="text-sm text-on-surface">{t('settings_alert_volume')}</span>
            <div className="flex flex-wrap gap-2">
              {volumeOptions.map((opt) => {
                const selected = settings.alertVolume === opt.value;
                return (
                  <button
                    key={opt.value}
                    type="button"
                    aria-pressed={selected}
                    onClick={() => {
                      updateSettings({ alertVolume: opt.value });
                      if (opt.value !== 'MUTE') {
                        feedbackManager.unlock();
                        feedbackManager.playPhaseChanged(
                          settings.alertSoundStyle,
                          'WORK',
                          opt.value,
                        );
                      }
                    }}
                    className={`min-h-9 rounded-full border px-3.5 text-xs font-semibold transition-colors ${
                      selected
                        ? 'border-transparent bg-primary-container text-on-primary-container'
                        : 'border-outline-variant bg-surface-container-low text-on-surface hover:bg-surface-container-high'
                    }`}
                  >
                    {opt.label}
                  </button>
                );
              })}
            </div>
          </div>

          <div className="flex flex-col gap-2">
            <span className="text-sm text-on-surface">{t('settings_sound_style')}</span>
            <div className="flex flex-wrap gap-2">
              {soundOptions.map((opt) => {
                const selected = settings.alertSoundStyle === opt.value;
                return (
                  <button
                    key={opt.value}
                    type="button"
                    aria-pressed={selected}
                    onClick={() => {
                      updateSettings({ alertSoundStyle: opt.value });
                      feedbackManager.unlock();
                      feedbackManager.playPhaseChanged(opt.value, 'WORK', settings.alertVolume);
                    }}
                    className={`min-h-9 rounded-full border px-3.5 text-xs font-semibold transition-colors ${
                      selected
                        ? 'border-transparent bg-primary-container text-on-primary-container'
                        : 'border-outline-variant bg-surface-container-low text-on-surface hover:bg-surface-container-high'
                    }`}
                  >
                    {opt.label}
                  </button>
                );
              })}
            </div>
          </div>
        </SectionCard>

        {/* Section 4: Workout Behavior (Keep Screen On feature-detected) */}
        <SectionCard title={t('settings_section_behavior')}>
          {canWakeLock ? (
            <SwitchRow
              label={t('settings_keep_screen_on')}
              checked={settings.keepScreenOn}
              onChange={(keepScreenOn) => updateSettings({ keepScreenOn })}
            />
          ) : null}
          <SwitchRow
            label={t('settings_skip_final_rest')}
            checked={settings.skipFinalRestOnLastSet}
            onChange={(skipFinalRestOnLastSet) => updateSettings({ skipFinalRestOnLastSet })}
          />
          <hr className="border-surface-container-high" />
          <SwitchRow
            label={t('settings_skip_nested_prep_cooldown')}
            description={t('settings_skip_nested_prep_cooldown_desc')}
            checked={settings.skipNestedPrepAndCooldown}
            onChange={(skipNestedPrepAndCooldown) => updateSettings({ skipNestedPrepAndCooldown })}
          />
        </SectionCard>

        {/* Section 5: General */}
        <SectionCard title={t('settings_section_general')}>
          <button
            type="button"
            onClick={() => setShowLanguageDialog(true)}
            className="flex min-h-12 w-full items-center gap-3 text-left"
          >
            <LanguageIcon className="h-5 w-5 shrink-0 text-on-surface-variant" />
            <div className="min-w-0 flex-1">
              <p className="text-sm font-medium text-on-surface">{t('settings_language_title')}</p>
              <p className="text-xs text-on-surface-variant">{activeLanguageLabel}</p>
            </div>
            <ChevronRightIcon className="h-5 w-5 shrink-0 text-on-surface-variant" />
          </button>
        </SectionCard>
      </div>

      {/* Language Picker Dialog */}
      <ModalDialog
        open={showLanguageDialog}
        onClose={() => setShowLanguageDialog(false)}
        ariaLabelledBy={langTitleId}
      >
        <div className="flex flex-col gap-3 p-6">
          <h1 id={langTitleId} className="text-xl font-semibold text-on-surface">
            {t('settings_language_dialog_title')}
          </h1>

          <div role="radiogroup" aria-labelledby={langTitleId} className="flex flex-col">
            {languageOptions.map((opt) => {
              const selected = language === opt.value;
              return (
                <button
                  key={opt.value}
                  type="button"
                  role="radio"
                  aria-checked={selected}
                  onClick={() => {
                    setLanguage(opt.value);
                    setShowLanguageDialog(false);
                  }}
                  className="flex min-h-12 items-center gap-3 rounded-xl px-2 text-left hover:bg-surface-container"
                >
                  <span
                    className={`flex h-5 w-5 items-center justify-center rounded-full border-2 ${
                      selected ? 'border-primary' : 'border-outline'
                    }`}
                  >
                    {selected ? <span className="h-2.5 w-2.5 rounded-full bg-primary" /> : null}
                  </span>
                  <span className="text-base text-on-surface">{opt.label}</span>
                </button>
              );
            })}
          </div>

          <div className="flex justify-end pt-1">
            <button
              type="button"
              onClick={() => setShowLanguageDialog(false)}
              className="min-h-12 rounded-full px-5 text-sm font-semibold text-primary hover:bg-primary/10"
            >
              {t('action_cancel')}
            </button>
          </div>
        </div>
      </ModalDialog>
    </div>
  );
}

function SectionCard({ title, children }: { title: string; children: React.ReactNode }) {
  return (
    <section className="flex flex-col gap-3 rounded-3xl bg-surface-container p-4">
      <h2 className="text-xs font-medium tracking-wider text-primary uppercase">{title}</h2>
      {children}
    </section>
  );
}

function SegmentedGroup<T extends string>({
  options,
  value,
  onChange,
}: {
  options: Array<{ value: T; label: string }>;
  value: T;
  onChange: (next: T) => void;
}) {
  return (
    <div className="grid grid-cols-3 overflow-hidden rounded-full border border-outline-variant">
      {options.map((opt, idx) => {
        const selected = opt.value === value;
        return (
          <button
            key={opt.value}
            type="button"
            aria-pressed={selected}
            onClick={() => onChange(opt.value)}
            className={`min-h-10 truncate px-2 text-xs font-semibold transition-colors ${
              idx > 0 ? 'border-l border-outline-variant' : ''
            } ${
              selected
                ? 'bg-primary-container text-on-primary-container'
                : 'bg-surface-container-low text-on-surface hover:bg-surface-container-high'
            }`}
          >
            {opt.label}
          </button>
        );
      })}
    </div>
  );
}

function SwitchRow({
  label,
  description,
  checked,
  onChange,
}: {
  label: string;
  description?: string;
  checked: boolean;
  onChange: (next: boolean) => void;
}) {
  return (
    <button
      type="button"
      role="switch"
      aria-checked={checked}
      onClick={() => onChange(!checked)}
      className="flex min-h-11 w-full items-center justify-between gap-3 py-0.5 text-left"
    >
      <div className="flex flex-1 flex-col gap-0.5">
        <span className="text-sm text-on-surface">{label}</span>
        {description ? (
          <span className="text-xs text-on-surface-variant">{description}</span>
        ) : null}
      </div>
      <span
        className={`relative inline-flex h-8 w-[52px] shrink-0 items-center rounded-full border-2 transition-colors ${
          checked
            ? 'border-primary bg-primary'
            : 'border-outline bg-surface-container-highest'
        }`}
      >
        <span
          className={`inline-block rounded-full transition-transform ${
            checked
              ? 'h-6 w-6 translate-x-[22px] bg-on-primary'
              : 'h-4 w-4 translate-x-1 bg-outline'
          }`}
        />
      </span>
    </button>
  );
}
