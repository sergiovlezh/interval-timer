import { useCallback, useEffect, useRef, useState } from 'react';
import { MenuGridIcon, RoutinesIcon, TimerIcon } from './components/Icons.tsx';
import { AppProvider, useApp } from './context/AppContext.tsx';
import { isTimerActive } from './domain/activeTimerEngine.ts';
import { I18nProvider, useI18n } from './i18n/index.tsx';
import { AboutScreen } from './screens/AboutScreen.tsx';
import { ActiveTimerScreen } from './screens/ActiveTimerScreen.tsx';
import { EditGroupScreen } from './screens/EditGroupScreen.tsx';
import { FaqScreen } from './screens/FaqScreen.tsx';
import { GroupsScreen } from './screens/GroupsScreen.tsx';
import { MenuScreen } from './screens/MenuScreen.tsx';
import { SettingsScreen } from './screens/SettingsScreen.tsx';
import { TimersScreen } from './screens/TimersScreen.tsx';

export type AppRoute =
  | { name: 'timers' }
  | { name: 'groups' }
  | { name: 'menu' }
  | { name: 'edit-group'; groupId: string | null }
  | { name: 'settings' }
  | { name: 'faq' }
  | { name: 'about' }
  | { name: 'active' };

type TopLevelTab = 'timers' | 'groups' | 'menu';

function isTopLevel(route: AppRoute): route is { name: TopLevelTab } {
  return route.name === 'timers' || route.name === 'groups' || route.name === 'menu';
}

function AppShell() {
  const { t } = useI18n();
  const { activeState } = useApp();
  const [stack, setStack] = useState<AppRoute[]>([{ name: 'timers' }]);
  const [activeBackNonce, setActiveBackNonce] = useState(0);
  const current = stack[stack.length - 1];
  const currentRef = useRef(current);
  currentRef.current = current;
  const activeRef = useRef(false);
  activeRef.current = isTimerActive(activeState);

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
      if (currentRef.current.name === 'active' && activeRef.current) {
        // Keep user on Active Timer and open exit confirmation modal.
        window.history.pushState({ depth: 2, activeGuard: true }, '');
        setActiveBackNonce((n) => n + 1);
        return;
      }
      setStack((prev) => (prev.length > 1 ? prev.slice(0, -1) : prev));
    };
    window.addEventListener('popstate', handlePop);
    return () => window.removeEventListener('popstate', handlePop);
  }, []);

  const showBottomBar = isTopLevel(current);

  const tabs: Array<{ name: TopLevelTab; label: string; icon: typeof TimerIcon }> = [
    { name: 'timers', label: t('tab_timers'), icon: TimerIcon },
    { name: 'groups', label: t('tab_groups'), icon: RoutinesIcon },
    { name: 'menu', label: t('tab_menu'), icon: MenuGridIcon },
  ];

  const renderScreen = () => {
    switch (current.name) {
      case 'timers':
        return (
          <TimersScreen
            onNavigateToActiveTimer={() => pushRoute({ name: 'active' })}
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
            groupId={current.groupId}
            onBack={popRoute}
          />
        );
      case 'menu':
        return (
          <MenuScreen
            onSettingsClick={() => pushRoute({ name: 'settings' })}
            onFaqClick={() => pushRoute({ name: 'faq' })}
            onAboutClick={() => pushRoute({ name: 'about' })}
          />
        );
      case 'settings':
        return <SettingsScreen onBack={popRoute} />;
      case 'faq':
        return <FaqScreen onBack={popRoute} />;
      case 'about':
        return <AboutScreen onBack={popRoute} />;
      case 'active':
        return (
          <ActiveTimerScreen
            backRequestNonce={activeBackNonce}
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
                className="flex flex-1 flex-col items-center justify-center gap-1 py-2.5 text-xs font-medium transition-colors"
              >
                <span
                  className={`flex h-8 w-16 items-center justify-center rounded-full transition-colors ${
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
