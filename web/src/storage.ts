import { BackupEnvelope, LifeAiRoutine, LifeAiTask, SyncQueueItem, UserPreferences } from './types';

const KEYS = {
  tasks: 'life_ai_tasks_v1',
  routines: 'life_ai_routines_v1',
  prefs: 'life_ai_prefs_v1',
  queue: 'life_ai_sync_queue_v1'
};

export const DEFAULT_PREFS: UserPreferences = {
  displayName: 'MK',
  languageCode: 'bn',
  themeMode: 'LIGHT',
  voiceGender: 'FEMALE',
  voiceEnabled: true,
  notificationsEnabled: true,
  callRemindersEnabled: false,
  syncEnabled: false,
  clientUpdatedAtMs: Date.now()
};

function todayAt(hour: number, minute: number): number {
  const d = new Date();
  d.setHours(hour, minute, 0, 0);
  return d.getTime();
}

const SEED_TASKS: LifeAiTask[] = [
  {
    id: 'seed_wakeup', title: 'ঘুম থেকে ওঠা', description: 'সকালের শুরু ও পানি পান',
    category: 'HEALTH', priority: 'HIGH', scheduledEpochMs: todayAt(5, 30), durationMinutes: 20,
    completed: true, reminderType: 'ALARM', repeatRule: 'DAILY', clientUpdatedAtMs: Date.now(), deleted: false
  },
  {
    id: 'seed_fajr', title: 'ফজরের নামাজ', description: 'দৈনিক ইবাদত ও তিলাওয়াত',
    category: 'PRAYER', priority: 'URGENT', scheduledEpochMs: todayAt(6, 0), durationMinutes: 30,
    completed: false, reminderType: 'NOTIFICATION', repeatRule: 'DAILY', clientUpdatedAtMs: Date.now(), deleted: false
  },
  {
    id: 'seed_breakfast', title: 'নাশতা ও পরিকল্পনা', description: 'স্বাস্থ্যকর সকালের খাবার',
    category: 'PERSONAL', priority: 'MEDIUM', scheduledEpochMs: todayAt(7, 0), durationMinutes: 30,
    completed: false, reminderType: 'NOTIFICATION', repeatRule: 'DAILY', clientUpdatedAtMs: Date.now(), deleted: false
  },
  {
    id: 'seed_focus', title: 'গভীর মনোযোগে কাজ', description: 'দিনের মূল প্রজেক্ট',
    category: 'WORK', priority: 'HIGH', scheduledEpochMs: todayAt(9, 30), durationMinutes: 90,
    completed: false, reminderType: 'NOTIFICATION', repeatRule: 'WEEKDAYS', clientUpdatedAtMs: Date.now(), deleted: false
  }
];

export function loadTasks(): LifeAiTask[] {
  const raw = localStorage.getItem(KEYS.tasks);
  if (!raw) {
    saveTasks(SEED_TASKS);
    return SEED_TASKS;
  }
  try {
    return (JSON.parse(raw) as LifeAiTask[]).filter((t) => !t.deleted);
  } catch {
    return SEED_TASKS;
  }
}

export function saveTasks(tasks: LifeAiTask[]): void {
  localStorage.setItem(KEYS.tasks, JSON.stringify(tasks));
}

export function loadRoutines(): LifeAiRoutine[] {
  const raw = localStorage.getItem(KEYS.routines);
  if (!raw) return [];
  try {
    return (JSON.parse(raw) as LifeAiRoutine[]).filter((r) => !r.deleted);
  } catch {
    return [];
  }
}

export function saveRoutines(routines: LifeAiRoutine[]): void {
  localStorage.setItem(KEYS.routines, JSON.stringify(routines));
}

export function loadPrefs(): UserPreferences {
  const raw = localStorage.getItem(KEYS.prefs);
  if (!raw) return DEFAULT_PREFS;
  try {
    return { ...DEFAULT_PREFS, ...JSON.parse(raw) };
  } catch {
    return DEFAULT_PREFS;
  }
}

export function savePrefs(prefs: UserPreferences): void {
  localStorage.setItem(KEYS.prefs, JSON.stringify(prefs));
}

export function enqueueSync(item: Omit<SyncQueueItem, 'id' | 'enqueuedAtMs'>): void {
  const current = loadQueue();
  current.push({
    ...item,
    id: `q_${Date.now()}_${Math.random().toString(36).slice(2, 7)}`,
    enqueuedAtMs: Date.now()
  });
  localStorage.setItem(KEYS.queue, JSON.stringify(current));
}

export function loadQueue(): SyncQueueItem[] {
  try {
    return JSON.parse(localStorage.getItem(KEYS.queue) || '[]');
  } catch {
    return [];
  }
}

export function clearQueue(): void {
  localStorage.setItem(KEYS.queue, '[]');
}

export function buildBackupJson(): string {
  const payload: BackupEnvelope = {
    app: 'LIFE_AI',
    schemaVersion: 1,
    exportedAtMs: Date.now(),
    tasks: loadTasks(),
    routines: loadRoutines(),
    preferences: loadPrefs()
  };
  return JSON.stringify(payload, null, 2);
}

export function restoreBackupJson(raw: string): { count: number } {
  const parsed = JSON.parse(raw) as BackupEnvelope;
  if (parsed.app !== 'LIFE_AI') throw new Error('Invalid LIFE AI backup file');
  saveTasks(parsed.tasks || []);
  saveRoutines(parsed.routines || []);
  if (parsed.preferences) savePrefs(parsed.preferences);
  return { count: (parsed.tasks?.length || 0) + (parsed.routines?.length || 0) };
}
