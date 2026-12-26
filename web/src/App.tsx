import { useCallback, useEffect, useRef, useState } from 'react';
import { LibraryIcon, MenuGridIcon, RoutinesIcon, TimerIcon } from './components/Icons.tsx';
import { AppProvider } from './context/AppContext.tsx';
import { I18nProvider, useI18n } from './i18n/index.tsx';
import { AboutScreen } from './screens/AboutScreen.tsx';
import { ActiveTimerScreen } from './screens/ActiveTimerScreen.tsx';
import { EditGroupScreen } from './screens/EditGroupScreen.tsx';
import { FaqScreen } from './screens/FaqScreen.tsx';
import { GroupsScreen } from './screens/GroupsScreen.tsx';
import { LibraryScreen } from './screens/LibraryScreen.tsx';
import { MenuScreen } from './screens/MenuScreen.tsx';
import { TagsScreen } from './screens/TagsScreen.tsx';
import { SettingsScreen } from './screens/SettingsScreen.tsx';
import { TimersScreen } from './screens/TimersScreen.tsx';

export type AppRoute =
  | { name: 'timers' }
  | { name: 'saved' }
  | { name: 'groups' }
  | { name: 'menu' }
  | { name: 'edit-group'; groupId: string | null }
  | { name: 'settings' }
  | { name: 'tags' }
  | { name: 'faq' }
  | { name: 'about' }
  | { name: 'active' };

type TopLevelTab = 'timers' | 'saved' | 'groups' | 'menu';

export type BackInterceptor = () => boolean;

function isTopLevel(route: AppRoute): route is { name: TopLevelTab } {
  return (
    route.name === 'timers' ||
    route.name === 'saved' ||
    route.name === 'groups' ||
    route.name === 'menu'
  );
}

function AppShell() {
  const { t } = useI18n();
  const [stack, setStack] = useState<AppRoute[]>([{ name: 'timers' }]);
  const [savedSubViewOpen, setSavedSubViewOpen] = useState(false);
  const backInterceptorRef = useRef<BackInterceptor | null>(null);
  const stackRef = useRef(stack);
  stackRef.current = stack;

  const registerBackInterceptor = useCallback((handler: BackInterceptor | null) => {
    backInterceptorRef.current = handler;
  }, []);

  const pushRoute = useCallback((route: AppRoute) => {
    setStack((prev) => {
      const top = prev[prev.length - 1];
      if (top.name === route.name && route.name !== 'edit-group') return prev;
      const next = [...prev, route];
      window.history.pushState({ depth: next.length }, '');
      return next;
    });
  }, []);

  const switchTab = useCallback((tab: TopLevelTab) => {
    setSavedSubViewOpen(false);
    setStack((prev) => {
      const top = prev[prev.length - 1];
      if (top.name === tab) return prev;
      const next: AppRoute[] =
        tab === 'timers' ? [{ name: 'timers' }] : [{ name: 'timers' }, { name: tab }];
      window.history.replaceState({ depth: next.length }, '');
      return next;
    });
  }, []);

  const popRoute = useCallback(() => {
    setStack((prev) => (prev.length > 1 ? prev.slice(0, -1) : prev));
  }, []);

  useEffect(() => {
    window.history.replaceState({ depth: 1 }, '');
    const handlePop = () => {
      // Allow the active screen (ActiveTimer, EditGroup, Library) to consume back presses
      // for drill-down breadcrumbs or exit confirmations without discarding state.
      if (backInterceptorRef.current && backInterceptorRef.current()) {
        window.history.pushState({ depth: stackRef.current.length, guarded: true }, '');
        return;
      }
      setStack((prev) => (prev.length > 1 ? prev.slice(0, -1) : prev));
    };
    window.addEventListener('popstate', handlePop);
    return () => window.removeEventListener('popstate', handlePop);
  }, []);

  const current = stack[stack.length - 1];
  const showBottomBar = isTopLevel(current) && !(current.name === 'saved' && savedSubViewOpen);

  const tabs: Array<{ name: TopLevelTab; label: string; icon: typeof TimerIcon }> = [
    { name: 'timers', label: t('tab_timers'), icon: TimerIcon },
    { name: 'saved', label: t('tab_saved'), icon: LibraryIcon },
    { name: 'groups', label: t('tab_groups'), icon: RoutinesIcon },
    { name: 'menu', label: t('tab_menu'), icon: MenuGridIcon },
  ];

  const renderScreen = () => {
    switch (current.name) {
      case 'timers':
        return (
          <TimersScreen
            onNavigateToActiveTimer={() => pushRoute({ name: 'active' })}
            onNavigateToSaved={() => switchTab('saved')}
          />
        );
      case 'groups':
        return (
          <GroupsScreen
            onNavigateToActiveTimer={() => pushRoute({ name: 'active' })}
            onCreateGroup={() => pushRoute({ name: 'edit-group', groupId: null })}
            onEditGroup={(groupId) => pushRoute({ name: 'edit-group', groupId })}
          />
        );
      case 'edit-group':
        return (
          <EditGroupScreen
            routineId={current.groupId}
            registerBackInterceptor={registerBackInterceptor}
            onBack={popRoute}
          />
        );
      case 'menu':
        return (
          <MenuScreen
            onSettingsClick={() => pushRoute({ name: 'settings' })}
            onTagsClick={() => pushRoute({ name: 'tags' })}
            onFaqClick={() => pushRoute({ name: 'faq' })}
            onAboutClick={() => pushRoute({ name: 'about' })}
          />
        );
      case 'saved':
        return (
          <LibraryScreen
            registerBackInterceptor={registerBackInterceptor}
            onNavigateToActiveTimer={() => pushRoute({ name: 'active' })}
            onSubViewActiveChange={setSavedSubViewOpen}
          />
        );
      case 'settings':
        return <SettingsScreen onBack={popRoute} />;
      case 'tags':
        return <TagsScreen onBack={popRoute} />;
      case 'faq':
        return <FaqScreen onBack={popRoute} />;
      case 'about':
        return <AboutScreen onBack={popRoute} />;
      case 'active':
        return (
          <ActiveTimerScreen
            registerBackInterceptor={registerBackInterceptor}
            onExitedOrDone={() => {
              setStack((prev) => {
                const next = prev.filter((r) => r.name !== 'active');
                return next.length > 0 ? next : [{ name: 'timers' }];
              });
            }}
          />
        );
    }
  };

  return (
    <div className="mx-auto flex min-h-dvh w-full max-w-[520px] flex-col bg-background text-on-background">
      <main className="flex flex-1 flex-col">{renderScreen()}</main>

      {showBottomBar ? (
        <nav
          aria-label="Primary"
          className="pb-safe sticky bottom-0 z-20 flex w-full border-t border-outline-variant/25 bg-surface-container-low"
        >
          {tabs.map(({ name, label, icon: Icon }) => {
            const selected = current.name === name;
            return (
              <button
                key={name}
                type="button"
                aria-current={selected ? 'page' : undefined}
                onClick={() => switchTab(name)}
                className="flex flex-1 flex-col items-center justify-center gap-1 py-2.5 text-[11px] font-medium transition-colors"
              >
                <span
                  className={`flex h-8 w-14 items-center justify-center rounded-full transition-colors ${
                    selected
                      ? 'bg-primary-container text-on-primary-container'
                      : 'text-on-surface-variant'
                  }`}
                >
                  <Icon className="h-5 w-5" />
                </span>
                <span className={selected ? 'text-on-surface' : 'text-on-surface-variant'}>
                  {label}
                </span>
              </button>
            );
          })}
        </nav>
      ) : null}
    </div>
  );
}

export function App() {
  return (
    <I18nProvider>
      <AppProvider>
        <AppShell />
      </AppProvider>
    </I18nProvider>
  );
}
