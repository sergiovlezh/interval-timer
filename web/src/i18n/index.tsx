import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';
import type { AppLanguage } from '../domain/models.ts';
import { loadLanguage, saveLanguage } from '../services/storage.ts';
import { en, es, type StringKey } from './strings.ts';

export type ResolvedLanguage = 'en' | 'es';

function detectSystemLanguage(): ResolvedLanguage {
  if (typeof navigator === 'undefined') return 'en';
  const candidates = navigator.languages?.length ? navigator.languages : [navigator.language];
  for (const tag of candidates) {
    if (tag.toLowerCase().startsWith('es')) return 'es';
    if (tag.toLowerCase().startsWith('en')) return 'en';
  }
  return 'en';
}

interface I18nContextValue {
  language: AppLanguage;
  resolvedLanguage: ResolvedLanguage;
  setLanguage: (lang: AppLanguage) => void;
  t: (key: StringKey, ...args: Array<string | number>) => string;
}

const I18nContext = createContext<I18nContextValue | null>(null);

export function I18nProvider({ children }: { children: ReactNode }) {
  const [language, setLanguageState] = useState<AppLanguage>(() => loadLanguage());
  const [systemLanguage, setSystemLanguage] = useState<ResolvedLanguage>(() =>
    detectSystemLanguage(),
  );

  useEffect(() => {
    const handleLanguageChange = () => setSystemLanguage(detectSystemLanguage());
    window.addEventListener('languagechange', handleLanguageChange);
    return () => window.removeEventListener('languagechange', handleLanguageChange);
  }, []);

  const resolvedLanguage: ResolvedLanguage =
    language === 'system' ? systemLanguage : language;

  useEffect(() => {
    document.documentElement.lang = resolvedLanguage;
  }, [resolvedLanguage]);

  const setLanguage = useCallback((lang: AppLanguage) => {
    setLanguageState(lang);
    saveLanguage(lang);
  }, []);

  const t = useCallback(
    (key: StringKey, ...args: Array<string | number>) => {
      const dict = resolvedLanguage === 'es' ? es : en;
      let text: string = dict[key] ?? en[key];
      for (let i = 0; i < args.length; i += 1) {
        text = text.replace(`{${i}}`, String(args[i]));
      }
      return text;
    },
    [resolvedLanguage],
  );

  const value = useMemo(
    () => ({ language, resolvedLanguage, setLanguage, t }),
    [language, resolvedLanguage, setLanguage, t],
  );

  return <I18nContext.Provider value={value}>{children}</I18nContext.Provider>;
}

export function useI18n(): I18nContextValue {
  const ctx = useContext(I18nContext);
  if (!ctx) throw new Error('useI18n must be used inside I18nProvider');
  return ctx;
}
