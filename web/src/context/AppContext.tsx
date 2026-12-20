import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
  useSyncExternalStore,
  type ReactNode,
} from 'react';
import type { ActiveTimerState } from '../domain/activeTimerEngine.ts';
import type { ExerciseTimer, RoutineGroup, TimerSettings } from '../domain/models.ts';
import { TimerFeedbackManager } from '../services/feedbackManager.ts';
import { usePwaInstall, type PwaInstallState } from '../services/pwa.ts';
import { TimerSessionController } from '../services/sessionController.ts';
import {
  loadGroups,
  loadSettings,
  loadTimers,
  saveGroups,
  saveSettings,
  saveTimers,
} from '../services/storage.ts';

interface AppContextValue {
  savedTimers: ExerciseTimer[];
  groups: RoutineGroup[];
  settings: TimerSettings;
  activeState: ActiveTimerState;
  sessionController: TimerSessionController;
  feedbackManager: TimerFeedbackManager;
  pwaInstall: PwaInstallState;
  saveTimer: (timer: ExerciseTimer) => void;
  deleteTimer: (timerId: string) => void;
  saveGroup: (group: RoutineGroup) => void;
  deleteGroup: (groupId: string) => void;
  updateSettings: (patch: Partial<TimerSettings>) => void;
}

const AppContext = createContext<AppContextValue | null>(null);

function applyThemeAttributes(settings: TimerSettings): void {
  if (typeof document === 'undefined') return;
  let isDark = true;
  if (settings.baseTheme === 'LIGHT') {
    isDark = false;
  } else if (settings.baseTheme === 'SYSTEM') {
    isDark = window.matchMedia('(prefers-color-scheme: dark)').matches;
  }

  const root = document.documentElement;
  root.dataset.theme = isDark ? 'oled' : 'light';
  root.dataset.accent = settings.accentPalette;
  root.style.colorScheme = isDark ? 'dark' : 'light';

  const themeMeta = document.querySelector('meta[name="theme-color"]');
  if (themeMeta) {
    themeMeta.setAttribute('content', isDark ? '#000000' : '#F9F9FC');
  }
}

export function AppProvider({ children }: { children: ReactNode }) {
  const [savedTimers, setSavedTimers] = useState<ExerciseTimer[]>(() => loadTimers());
  const [groups, setGroups] = useState<RoutineGroup[]>(() => loadGroups());
  const [settings, setSettings] = useState<TimerSettings>(() => loadSettings());
  const settingsRef = useRef(settings);
  settingsRef.current = settings;

  const feedbackManager = useMemo(() => new TimerFeedbackManager(), []);
  const sessionController = useMemo(
    () => new TimerSessionController(feedbackManager, () => settingsRef.current),
    [feedbackManager],
  );
  const pwaInstall = usePwaInstall();

  const activeState = useSyncExternalStore(
    sessionController.subscribe,
    sessionController.getSnapshot,
    sessionController.getSnapshot,
  );

  useEffect(() => {
    applyThemeAttributes(settings);
    sessionController.refreshWakeLock();
    if (settings.baseTheme !== 'SYSTEM') return;

    const mq = window.matchMedia('(prefers-color-scheme: dark)');
    const onChange = () => applyThemeAttributes(settingsRef.current);
    mq.addEventListener('change', onChange);
    return () => mq.removeEventListener('change', onChange);
  }, [settings, sessionController]);

  const saveTimer = useCallback((timer: ExerciseTimer) => {
    setSavedTimers((prev) => {
      const idx = prev.findIndex((item) => item.id === timer.id);
      const next = idx >= 0 ? prev.map((item) => (item.id === timer.id ? timer : item)) : [...prev, timer];
      saveTimers(next);
      return next;
    });
  }, []);

  const deleteTimer = useCallback((timerId: string) => {
    setSavedTimers((prev) => {
      const next = prev.filter((item) => item.id !== timerId);
      saveTimers(next);
      return next;
    });
  }, []);

  const saveGroup = useCallback((group: RoutineGroup) => {
    setGroups((prev) => {
      const idx = prev.findIndex((item) => item.id === group.id);
      const next = idx >= 0 ? prev.map((item) => (item.id === group.id ? group : item)) : [...prev, group];
      saveGroups(next);
      return next;
    });
  }, []);

  const deleteGroup = useCallback((groupId: string) => {
    setGroups((prev) => {
      const next = prev.filter((item) => item.id !== groupId);
      saveGroups(next);
      return next;
    });
  }, []);

  const updateSettings = useCallback((patch: Partial<TimerSettings>) => {
    setSettings((prev) => {
      const next = { ...prev, ...patch };
      saveSettings(next);
      return next;
    });
  }, []);

  const value = useMemo<AppContextValue>(
    () => ({
      savedTimers,
      groups,
      settings,
      activeState,
      sessionController,
      feedbackManager,
      pwaInstall,
      saveTimer,
      deleteTimer,
      saveGroup,
      deleteGroup,
      updateSettings,
    }),
    [
      savedTimers,
      groups,
      settings,
      activeState,
      sessionController,
      feedbackManager,
      pwaInstall,
      saveTimer,
      deleteTimer,
      saveGroup,
      deleteGroup,
      updateSettings,
    ],
  );

  return <AppContext.Provider value={value}>{children}</AppContext.Provider>;
}

export function useApp(): AppContextValue {
  const ctx = useContext(AppContext);
  if (!ctx) throw new Error('useApp must be used inside AppProvider');
  return ctx;
}
