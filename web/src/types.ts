export type TaskCategory = 'PRAYER' | 'WORK' | 'HEALTH' | 'STUDY' | 'PERSONAL' | 'FAMILY' | 'FINANCE';
export type TaskPriority = 'LOW' | 'MEDIUM' | 'HIGH' | 'URGENT';
export type ReminderType = 'NONE' | 'NOTIFICATION' | 'ALARM' | 'CALL_STYLE';
export type RepeatRule = 'NONE' | 'DAILY' | 'WEEKLY' | 'WEEKDAYS';
export type RoutineCadence = 'DAILY' | 'WEEKLY';
export type AppLanguage = 'bn' | 'en' | 'ar';
export type ThemeMode = 'SYSTEM' | 'LIGHT' | 'DARK';
export type VoiceGender = 'FEMALE' | 'MALE';

export interface LifeAiTask {
  id: string;
  title: string;
  description: string;
  category: TaskCategory;
  priority: TaskPriority;
  scheduledEpochMs: number;
  durationMinutes: number;
  completed: boolean;
  reminderType: ReminderType;
  repeatRule: RepeatRule;
  clientUpdatedAtMs: number;
  deleted: boolean;
}

export interface LifeAiRoutine {
  id: string;
  title: string;
  cadence: RoutineCadence;
  hour: number;
  minute: number;
  daysMask: number;
  category: TaskCategory;
  active: boolean;
  reminderType: ReminderType;
  clientUpdatedAtMs: number;
  deleted: boolean;
}

export interface UserPreferences {
  displayName: string;
  languageCode: AppLanguage;
  themeMode: ThemeMode;
  voiceGender: VoiceGender;
  voiceEnabled: boolean;
  notificationsEnabled: boolean;
  callRemindersEnabled: boolean;
  syncEnabled: boolean;
  clientUpdatedAtMs: number;
}

export interface SyncQueueItem {
  id: string;
  entityType: 'TASK' | 'ROUTINE' | 'PREFERENCES';
  entityId: string;
  operation: 'UPSERT' | 'DELETE';
  enqueuedAtMs: number;
}

export interface BackupEnvelope {
  app: 'LIFE_AI';
  schemaVersion: 1;
  exportedAtMs: number;
  tasks: LifeAiTask[];
  routines: LifeAiRoutine[];
  preferences: UserPreferences;
}
