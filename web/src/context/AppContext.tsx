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
import {
  BUILTIN_BLOCK_TYPES,
  MAX_QUICK_ACCESS_TIMERS,
  type BlockTypeDefinition,
  type GroupTypeDefinition,
  type LibraryItem,
  type Routine,
  type TimerSettings,
} from '../domain/models.ts';
import {
  countPinnedQuickAccess,
  isQuickBuilderCompatible,
} from '../domain/quickBuilderCompat.ts';
import { TimerFeedbackManager } from '../services/feedbackManager.ts';
import { usePwaInstall, type PwaInstallState } from '../services/pwa.ts';
import { TimerSessionController } from '../services/sessionController.ts';
import {
  countBlockTypeReferences,
  deleteBlockTypeAndReassign,
  deleteGroupTypeAndNullify,
  loadSettings,
  migrateV1ToV2IfNeeded,
  saveCustomBlockTypes,
  saveGroupTypes,
  saveLibrary,
  saveRoutines,
  saveSettings,
} from '../services/storage.ts';

export interface CatalogSnapshot {
  library: LibraryItem[];
  routines: Routine[];
  groupTypes: GroupTypeDefinition[];
  customBlockTypes: BlockTypeDefinition[];
}

export interface PinUpdateResult {
  ok: boolean;
  reason?: 'limit' | 'incompatible';
}

interface AppContextValue {
  library: LibraryItem[];
  routines: Routine[];
  customBlockTypes: BlockTypeDefinition[];
  blockTypes: BlockTypeDefinition[];
  groupTypes: GroupTypeDefinition[];
  storageWarning: boolean;
  settings: TimerSettings;
  activeState: ActiveTimerState;
  sessionController: TimerSessionController;
  feedbackManager: TimerFeedbackManager;
  pwaInstall: PwaInstallState;
  saveLibraryItem: (item: LibraryItem) => { unpinnedForCompat: boolean };
  deleteLibraryItem: (itemId: string) => void;
  setLibraryItemPinned: (itemId: string, pinned: boolean) => PinUpdateResult;
  touchLibraryItemUsed: (itemId: string) => void;
  restoreCatalogSnapshot: (snapshot: CatalogSnapshot) => void;
  saveRoutine: (routine: Routine) => void;
  deleteRoutine: (routineId: string) => void;
  saveCustomBlockType: (blockType: BlockTypeDefinition) => void;
  countBlockTypeRefs: (blockTypeId: string) => number;
  deleteCustomBlockType: (blockTypeId: string) => void;
  saveGroupType: (groupType: GroupTypeDefinition) => void;
  deleteGroupType: (groupTypeId: string) => void;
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
  const initialBootstrap = useMemo(() => migrateV1ToV2IfNeeded(), []);

  const [library, setLibrary] = useState<LibraryItem[]>(() => initialBootstrap.library);
  const [routines, setRoutines] = useState<Routine[]>(() => initialBootstrap.routines);
  const [customBlockTypes, setCustomBlockTypes] = useState<BlockTypeDefinition[]>(
    () => initialBootstrap.customBlockTypes,
  );
  const [groupTypes, setGroupTypes] = useState<GroupTypeDefinition[]>(
    () => initialBootstrap.groupTypes,
  );
  const [storageWarning, setStorageWarning] = useState<boolean>(initialBootstrap.storageWarning);
  const [settings, setSettings] = useState<TimerSettings>(() => loadSettings());

  const settingsRef = useRef(settings);
  settingsRef.current = settings;
  const libraryRef = useRef(library);
  libraryRef.current = library;
  const routinesRef = useRef(routines);
  routinesRef.current = routines;
  const customBlockTypesRef = useRef(customBlockTypes);
  customBlockTypesRef.current = customBlockTypes;
  const groupTypesRef = useRef(groupTypes);
  groupTypesRef.current = groupTypes;

  const blockTypes = useMemo<BlockTypeDefinition[]>(
    () => [...BUILTIN_BLOCK_TYPES, ...customBlockTypes],
    [customBlockTypes],
  );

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

  const saveLibraryItem = useCallback((item: LibraryItem): { unpinnedForCompat: boolean } => {
    let unpinnedForCompat = false;
    let normalized: LibraryItem =
      item.lastUsedAt !== undefined ? item : { ...item, lastUsedAt: Date.now() };
    if (
      normalized.kind === 'group' &&
      normalized.pinnedToQuickAccess &&
      !isQuickBuilderCompatible(normalized)
    ) {
      normalized = { ...normalized, pinnedToQuickAccess: false };
      unpinnedForCompat = true;
    }

    if (
      normalized.kind === 'group' &&
      normalized.pinnedToQuickAccess &&
      countPinnedQuickAccess(libraryRef.current.filter((x) => x.id !== normalized.id)) >=
        MAX_QUICK_ACCESS_TIMERS
    ) {
      normalized = { ...normalized, pinnedToQuickAccess: false };
    }

    setLibrary((prev) => {
      const idx = prev.findIndex((x) => x.id === normalized.id);
      const next =
        idx >= 0 ? prev.map((x) => (x.id === normalized.id ? normalized : x)) : [...prev, normalized];
      if (!saveLibrary(next)) setStorageWarning(true);
      return next;
    });
    return { unpinnedForCompat };
  }, []);

  const deleteLibraryItem = useCallback((itemId: string) => {
    setLibrary((prev) => {
      const next = prev.filter((item) => item.id !== itemId);
      if (!saveLibrary(next)) setStorageWarning(true);
      return next;
    });
  }, []);

  const setLibraryItemPinned = useCallback(
    (itemId: string, pinned: boolean): PinUpdateResult => {
      const target = libraryRef.current.find((item) => item.id === itemId);
      if (!target || target.kind !== 'group') return { ok: false, reason: 'incompatible' };
      if (pinned) {
        if (!isQuickBuilderCompatible(target)) {
          return { ok: false, reason: 'incompatible' };
        }
        const otherPinned = countPinnedQuickAccess(
          libraryRef.current.filter((item) => item.id !== itemId),
        );
        if (otherPinned >= MAX_QUICK_ACCESS_TIMERS) {
          return { ok: false, reason: 'limit' };
        }
      }

      setLibrary((prev) => {
        const next = prev.map((item) => {
          if (item.id !== itemId || item.kind !== 'group') return item;
          if (pinned && !isQuickBuilderCompatible(item)) return item;
          return { ...item, pinnedToQuickAccess: pinned };
        });
        if (!saveLibrary(next)) setStorageWarning(true);
        return next;
      });
      return { ok: true };
    },
    [],
  );

  const touchLibraryItemUsed = useCallback((itemId: string) => {
    const now = Date.now();
    setLibrary((prev) => {
      if (!prev.some((item) => item.id === itemId)) return prev;
      const next = prev.map((item) =>
        item.id === itemId ? { ...item, lastUsedAt: now } : item,
      );
      if (!saveLibrary(next)) setStorageWarning(true);
      return next;
    });
  }, []);

  const restoreCatalogSnapshot = useCallback((snapshot: CatalogSnapshot) => {
    setLibrary(snapshot.library);
    setRoutines(snapshot.routines);
    setGroupTypes(snapshot.groupTypes);
    setCustomBlockTypes(snapshot.customBlockTypes);
    const ok =
      saveLibrary(snapshot.library) &&
      saveRoutines(snapshot.routines) &&
      saveGroupTypes(snapshot.groupTypes) &&
      saveCustomBlockTypes(snapshot.customBlockTypes);
    if (!ok) setStorageWarning(true);
  }, []);

  const saveRoutine = useCallback((routine: Routine) => {
    setRoutines((prev) => {
      const idx = prev.findIndex((item) => item.id === routine.id);
      const next =
        idx >= 0 ? prev.map((item) => (item.id === routine.id ? routine : item)) : [...prev, routine];
      if (!saveRoutines(next)) setStorageWarning(true);
      return next;
    });
  }, []);

  const deleteRoutine = useCallback((routineId: string) => {
    setRoutines((prev) => {
      const next = prev.filter((item) => item.id !== routineId);
      if (!saveRoutines(next)) setStorageWarning(true);
      return next;
    });
  }, []);

  const saveCustomBlockType = useCallback((blockType: BlockTypeDefinition) => {
    setCustomBlockTypes((prev) => {
      const idx = prev.findIndex((bt) => bt.id === blockType.id);
      const next =
        idx >= 0 ? prev.map((bt) => (bt.id === blockType.id ? blockType : bt)) : [...prev, blockType];
      if (!saveCustomBlockTypes(next)) setStorageWarning(true);
      return next;
    });
  }, []);

  const countBlockTypeRefs = useCallback((blockTypeId: string): number => {
    return countBlockTypeReferences(blockTypeId, libraryRef.current, routinesRef.current);
  }, []);

  const deleteCustomBlockType = useCallback((blockTypeId: string) => {
    const res = deleteBlockTypeAndReassign(
      blockTypeId,
      customBlockTypesRef.current,
      libraryRef.current,
      routinesRef.current,
    );
    setCustomBlockTypes(res.customBlockTypes);
    setLibrary(res.library);
    setRoutines(res.routines);
    const ok =
      saveCustomBlockTypes(res.customBlockTypes) &&
      saveLibrary(res.library) &&
      saveRoutines(res.routines);
    if (!ok) setStorageWarning(true);
  }, []);

  const saveGroupType = useCallback((groupType: GroupTypeDefinition) => {
    setGroupTypes((prev) => {
      const idx = prev.findIndex((gt) => gt.id === groupType.id);
      const next =
        idx >= 0 ? prev.map((gt) => (gt.id === groupType.id ? groupType : gt)) : [...prev, groupType];
      if (!saveGroupTypes(next)) setStorageWarning(true);
      return next;
    });
  }, []);

  const deleteGroupType = useCallback((groupTypeId: string) => {
    const res = deleteGroupTypeAndNullify(
      groupTypeId,
      groupTypesRef.current,
      libraryRef.current,
      routinesRef.current,
    );
    setGroupTypes(res.groupTypes);
    setLibrary(res.library);
    setRoutines(res.routines);
    const ok =
      saveGroupTypes(res.groupTypes) &&
      saveLibrary(res.library) &&
      saveRoutines(res.routines);
    if (!ok) setStorageWarning(true);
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
      library,
      routines,
      customBlockTypes,
      blockTypes,
      groupTypes,
      storageWarning,
      settings,
      activeState,
      sessionController,
      feedbackManager,
      pwaInstall,
      saveLibraryItem,
      deleteLibraryItem,
      setLibraryItemPinned,
      touchLibraryItemUsed,
      restoreCatalogSnapshot,
      saveRoutine,
      deleteRoutine,
      saveCustomBlockType,
      countBlockTypeRefs,
      deleteCustomBlockType,
      saveGroupType,
      deleteGroupType,
      updateSettings,
    }),
    [
      library,
      routines,
      customBlockTypes,
      blockTypes,
      groupTypes,
      storageWarning,
      settings,
      activeState,
      sessionController,
      feedbackManager,
      pwaInstall,
      saveLibraryItem,
      deleteLibraryItem,
      setLibraryItemPinned,
      touchLibraryItemUsed,
      restoreCatalogSnapshot,
      saveRoutine,
      deleteRoutine,
      saveCustomBlockType,
      countBlockTypeRefs,
      deleteCustomBlockType,
      saveGroupType,
      deleteGroupType,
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
