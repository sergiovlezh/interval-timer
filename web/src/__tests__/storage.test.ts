import { beforeEach, describe, expect, it } from 'vitest';
import { DEFAULT_SETTINGS, type ExerciseTimer, type RoutineGroup } from '../domain/models.ts';
import {
  loadGroups,
  loadLanguage,
  loadSettings,
  loadTimers,
  saveGroups,
  saveLanguage,
  saveSettings,
  saveTimers,
  STORAGE_KEYS,
} from '../services/storage.ts';

class MemoryStorage implements Storage {
  private map = new Map<string, string>();
  get length(): number {
    return this.map.size;
  }
  clear(): void {
    this.map.clear();
  }
  getItem(key: string): string | null {
    return this.map.get(key) ?? null;
  }
  key(index: number): string | null {
    return Array.from(this.map.keys())[index] ?? null;
  }
  removeItem(key: string): void {
    this.map.delete(key);
  }
  setItem(key: string, value: string): void {
    this.map.set(key, value);
  }
}

describe('storage', () => {
  beforeEach(() => {
    (globalThis as { localStorage?: Storage }).localStorage = new MemoryStorage();
  });

  it('round-trips timers, groups, settings, and language', () => {
    const timer: ExerciseTimer = {
      kind: 'exercise',
      id: 't-1',
      name: 'HIIT',
      sets: 4,
      workSeconds: 40,
      restSeconds: 20,
      prepSeconds: 10,
      coolDownSeconds: 30,
      pinnedToQuickAccess: true,
    };
    const group: RoutineGroup = {
      id: 'g-1',
      name: 'Morning',
      rounds: 2,
      pinnedToQuickAccess: false,
      items: [
        { kind: 'block', id: 'b-1', name: 'Warm-up', durationSeconds: 120, iconName: 'timer' },
        timer,
      ],
    };

    saveTimers([timer]);
    saveGroups([group]);
    saveSettings({ ...DEFAULT_SETTINGS, baseTheme: 'LIGHT', alertVolume: 'NORMAL' });
    saveLanguage('es');

    expect(loadTimers()).toEqual([timer]);
    expect(loadGroups()).toEqual([group]);
    expect(loadSettings()).toEqual({
      ...DEFAULT_SETTINGS,
      baseTheme: 'LIGHT',
      alertVolume: 'NORMAL',
    });
    expect(loadLanguage()).toBe('es');

    saveLanguage('system');
    expect(loadLanguage()).toBe('system');
  });

  it('falls back safely on corrupted JSON or invalid values', () => {
    localStorage.setItem(STORAGE_KEYS.timers, '{broken');
    localStorage.setItem(STORAGE_KEYS.groups, '[{"id":"","name":"x","items":[]}]');
    localStorage.setItem(STORAGE_KEYS.settings, '{"baseTheme":"INVALID","alertVolume":"LOUD"}');
    localStorage.setItem(STORAGE_KEYS.language, 'fr');

    expect(loadTimers()).toEqual([]);
    expect(loadGroups()).toEqual([]);
    expect(loadSettings()).toEqual({
      ...DEFAULT_SETTINGS,
      baseTheme: 'OLED_BLACK',
      alertVolume: 'LOUD',
    });
    expect(loadLanguage()).toBe('system');
  });
});
