import { AppLanguage, TaskCategory } from './types';

export const COPY: Record<AppLanguage, {
  greeting: string;
  subtitle: string;
  dashboard: string;
  calendar: string;
  tasks: string;
  reports: string;
  settings: string;
  backup: string;
  todayProgress: string;
  nextTask: string;
  todaySchedule: string;
  productivity: string;
  addTask: string;
  viewAll: string;
  completed: string;
  offlineNote: string;
  browserLimitNote: string;
  installPwa: string;
  voiceTest: string;
  enableNotifications: string;
  exportJson: string;
  importJson: string;
  categories: Record<TaskCategory, string>;
}> = {
  bn: {
    greeting: 'আসসালামু আলাইকুম!',
    subtitle: 'আপনার দিনটি হোক সফল!',
    dashboard: 'ড্যাশবোর্ড',
    calendar: 'ক্যালেন্ডার',
    tasks: 'কাজ',
    reports: 'রিপোর্ট',
    settings: 'সেটিংস',
    backup: 'ব্যাকআপ',
    todayProgress: 'আজকের অগ্রগতি',
    nextTask: 'পরবর্তী কাজ',
    todaySchedule: 'আজকের সময়সূচি',
    productivity: 'উৎপাদনশীলতা',
    addTask: 'নতুন কাজ',
    viewAll: 'দেখুন সব',
    completed: 'সম্পন্ন',
    offlineNote: 'ইন্টারনেট ছাড়াও কাজ করে (PWA Offline-First)',
    browserLimitNote: 'নোট: ওয়েব ব্রাউজার Android-এর মতো ব্যাকগ্রাউন্ড কল বা নির্ভুল অ্যালার্ম দিতে পারে না।',
    installPwa: 'অ্যাপ ইনস্টল করুন',
    voiceTest: 'ভয়েস পরীক্ষা',
    enableNotifications: 'ব্রাউজার নোটিফিকেশন চালু করুন',
    exportJson: 'JSON ব্যাকআপ সেভ',
    importJson: 'ব্যাকআপ রিস্টোর',
    categories: {
      PRAYER: 'নামাজ', WORK: 'কাজ', HEALTH: 'স্বাস্থ্য',
      STUDY: 'পড়াশোনা', PERSONAL: 'ব্যক্তিগত', FAMILY: 'পরিবার', FINANCE: 'অর্থ'
    }
  },
  en: {
    greeting: 'Assalamu Alaikum!',
    subtitle: 'Make today productive and peaceful!',
    dashboard: 'Dashboard',
    calendar: 'Calendar',
    tasks: 'Tasks',
    reports: 'Reports',
    settings: 'Settings',
    backup: 'Backup',
    todayProgress: "Today's Progress",
    nextTask: 'Up Next',
    todaySchedule: "Today's Schedule",
    productivity: 'Productivity',
    addTask: 'New Task',
    viewAll: 'View all',
    completed: 'Done',
    offlineNote: 'Works offline with PWA caching & local queue',
    browserLimitNote: 'Note: Web browsers cannot perform native Android background call-style reminders or exact alarms.',
    installPwa: 'Install Web App',
    voiceTest: 'Test Voice',
    enableNotifications: 'Enable Browser Notifications',
    exportJson: 'Export JSON Backup',
    importJson: 'Restore JSON Backup',
    categories: {
      PRAYER: 'Prayer', WORK: 'Work', HEALTH: 'Health',
      STUDY: 'Study', PERSONAL: 'Personal', FAMILY: 'Family', FINANCE: 'Finance'
    }
  },
  ar: {
    greeting: 'السلام عليكم!',
    subtitle: 'أتمنى لك يومًا مثمرًا وموفقًا!',
    dashboard: 'لوحة التحكم',
    calendar: 'التقويم',
    tasks: 'المهام',
    reports: 'التقارير',
    settings: 'الإعدادات',
    backup: 'النسخ الاحتياطي',
    todayProgress: 'إنجاز اليوم',
    nextTask: 'المهمة التالية',
    todaySchedule: 'جدول اليوم',
    productivity: 'الإنتاجية',
    addTask: 'مهمة جديدة',
    viewAll: 'عرض الكل',
    completed: 'مكتمل',
    offlineNote: 'يعمل بدون إنترنت مع تخزين PWA المحلي',
    browserLimitNote: 'ملاحظة: لا يمكن للمتصفحات تنفيذ تذكيرات المكالمات أو المنبهات الدقيقة في الخلفية مثل Android.',
    installPwa: 'تثبيت التطبيق',
    voiceTest: 'تجربة الصوت',
    enableNotifications: 'تفعيل إشعارات المتصفح',
    exportJson: 'تصدير JSON',
    importJson: 'استعادة JSON',
    categories: {
      PRAYER: 'الصلاة', WORK: 'العمل', HEALTH: 'الصحة',
      STUDY: 'الدراسة', PERSONAL: 'شخصي', FAMILY: 'العائلة', FINANCE: 'المالية'
    }
  }
};
