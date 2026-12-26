import React, { useEffect, useMemo, useState } from 'react';
import {
  BarChart3, Bell, Calendar, CheckCircle2, Circle, Cloud,
  Download, Home, Moon, Plus, Settings, Sun, Upload, Volume2
} from 'lucide-react';
import { COPY } from './i18n';
import {
  buildBackupJson, enqueueSync, loadPrefs, loadTasks,
  restoreBackupJson, savePrefs, saveTasks
} from './storage';
import { AppLanguage, LifeAiTask, TaskCategory, UserPreferences } from './types';
import { requestBrowserNotificationPermission, showBrowserNotification, speakText } from './voice';
import { syncTasksToFirestore, webSignInWithGoogle } from './firebase';

type Tab = 'dashboard' | 'calendar' | 'tasks' | 'reports' | 'settings';

export default function App() {
  const [tasks, setTasks] = useState<LifeAiTask[]>(() => loadTasks());
  const [prefs, setPrefs] = useState<UserPreferences>(() => loadPrefs());
  const [tab, setTab] = useState<Tab>('dashboard');
  const [query, setQuery] = useState('');
  const [newTitle, setNewTitle] = useState('');
  const [syncMsg, setSyncMsg] = useState('');
  const [now, setNow] = useState(new Date());

  const copy = COPY[prefs.languageCode];
  const isDark = prefs.themeMode === 'DARK';

  useEffect(() => {
    document.documentElement.setAttribute('data-theme', isDark ? 'dark' : 'light');
    document.documentElement.setAttribute('dir', prefs.languageCode === 'ar' ? 'rtl' : 'ltr');
    document.documentElement.setAttribute('lang', prefs.languageCode);
  }, [isDark, prefs.languageCode]);

  useEffect(() => {
    const id = setInterval(() => setNow(new Date()), 30000);
    return () => clearInterval(id);
  }, []);

  const doneCount = useMemo(() => tasks.filter((t) => t.completed).length, [tasks]);
  const pct = tasks.length ? Math.round((doneCount / tasks.length) * 100) : 0;
  const nextTask = useMemo(
    () => tasks.filter((t) => !t.completed).sort((a, b) => a.scheduledEpochMs - b.scheduledEpochMs)[0],
    [tasks]
  );

  const filtered = useMemo(
    () => tasks.filter((t) => t.title.toLowerCase().includes(query.toLowerCase())),
    [tasks, query]
  );

  const updatePrefs = (patch: Partial<UserPreferences>) => {
    const next = { ...prefs, ...patch, clientUpdatedAtMs: Date.now() };
    setPrefs(next);
    savePrefs(next);
  };

  const addTask = (e: React.FormEvent) => {
    e.preventDefault();
    if (!newTitle.trim()) return;
    const task: LifeAiTask = {
      id: `task_${Date.now()}`,
      title: newTitle.trim().slice(0, 160),
      description: '',
      category: 'PERSONAL' as TaskCategory,
      priority: 'MEDIUM',
      scheduledEpochMs: Date.now() + 3600_000,
      durationMinutes: 30,
      completed: false,
      reminderType: 'NOTIFICATION',
      repeatRule: 'NONE',
      clientUpdatedAtMs: Date.now(),
      deleted: false
    };
    const next = [...tasks, task];
    setTasks(next);
    saveTasks(next);
    enqueueSync({ entityType: 'TASK', entityId: task.id, operation: 'UPSERT' });
    setNewTitle('');
  };

  const toggleTask = (id: string) => {
    const next = tasks.map((t) =>
      t.id === id ? { ...t, completed: !t.completed, clientUpdatedAtMs: Date.now() } : t
    );
    setTasks(next);
    saveTasks(next);
    enqueueSync({ entityType: 'TASK', entityId: id, operation: 'UPSERT' });
  };

  const handleExport = () => {
    const blob = new Blob([buildBackupJson()], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = 'life_ai_backup.json';
    a.click();
    URL.revokeObjectURL(url);
  };

  const handleImport = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const reader = new FileReader();
    reader.onload = () => {
      try {
        const res = restoreBackupJson(String(reader.result));
        setTasks(loadTasks());
        setPrefs(loadPrefs());
        setSyncMsg(`Restored ${res.count} records.`);
      } catch (err) {
        setSyncMsg(String(err));
      }
    };
    reader.readAsText(file);
  };

  const handleCloudSync = async () => {
    try {
      await webSignInWithGoogle();
      const merged = await syncTasksToFirestore(tasks);
      setTasks(merged);
      saveTasks(merged);
      setSyncMsg('Synced across Android & Web!');
    } catch (err) {
      setSyncMsg((err as Error).message);
    }
  };

  const navItems: { id: Tab; label: string; icon: React.ReactNode }[] = [
    { id: 'dashboard', label: copy.dashboard, icon: <Home size={18} /> },
    { id: 'calendar', label: copy.calendar, icon: <Calendar size={18} /> },
    { id: 'tasks', label: copy.tasks, icon: <CheckCircle2 size={18} /> },
    { id: 'reports', label: copy.reports, icon: <BarChart3 size={18} /> },
    { id: 'settings', label: copy.settings, icon: <Settings size={18} /> }
  ];

  return (
    <div className="layout">
      <aside className="sidebar">
        <div className="brand">
          <img src="/icon-192.png" alt="LIFE AI" width={34} height={34} style={{ borderRadius: 10 }} />
          <span>LIFE AI</span>
        </div>
        {navItems.map((item) => (
          <button
            key={item.id}
            className={`nav-btn ${tab === item.id ? 'active' : ''}`}
            onClick={() => setTab(item.id)}
          >
            {item.icon}
            <span>{item.label}</span>
          </button>
        ))}
      </aside>

      <main className="main">
        <header className="topbar">
          <input
            className="search"
            placeholder={`${copy.tasks}...`}
            value={query}
            onChange={(e) => setQuery(e.target.value)}
          />
          <div style={{ display: 'flex', gap: 8, alignItems: 'center' }}>
            <button
              className="btn-outline"
              onClick={() => updatePrefs({ themeMode: isDark ? 'LIGHT' : 'DARK' })}
              aria-label="Toggle theme"
            >
              {isDark ? <Sun size={16} /> : <Moon size={16} />}
            </button>
            <button
              className="btn-outline"
              onClick={async () => {
                const perm = await requestBrowserNotificationPermission();
                if (perm === 'granted') {
                  showBrowserNotification('LIFE AI', copy.greetingSubtitle);
                }
              }}
              aria-label={copy.enableNotifications}
            >
              <Bell size={16} />
            </button>
          </div>
        </header>

        {(tab === 'dashboard' || tab === 'calendar') && (
          <>
            <div className="grid">
              <div className="card">
                <h2 style={{ margin: '0 0 4px' }}>{copy.greeting}</h2>
                <p style={{ margin: 0, color: 'var(--muted)' }}>{copy.subtitle}</p>
                <div style={{ marginTop: 14, fontSize: 28, fontWeight: 800 }}>
                  {now.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}
                </div>
                <div style={{ color: 'var(--muted)', fontSize: 13 }}>
                  {now.toLocaleDateString()}
                </div>
              </div>

              <div className="card" style={{ display: 'flex', alignItems: 'center', gap: 18 }}>
                <div
                  className="progress-ring"
                  style={{
                    background: `conic-gradient(var(--emerald) ${pct * 3.6}deg, var(--surface-alt) 0deg)`
                  }}
                >
                  <div
                    style={{
                      width: 72, height: 72, borderRadius: '50%', background: 'var(--surface)',
                      display: 'grid', placeItems: 'center'
                    }}
                  >
                    {pct}%
                  </div>
                </div>
                <div>
                  <div style={{ fontWeight: 700, fontSize: 17 }}>{copy.todayProgress}</div>
                  <div style={{ color: 'var(--muted)' }}>{doneCount} / {tasks.length}</div>
                </div>
              </div>

              <div className="card card-blue">
                <div style={{ opacity: 0.85, fontSize: 13 }}>{copy.nextTask}</div>
                <div style={{ fontSize: 20, fontWeight: 700, marginTop: 8 }}>
                  {nextTask ? nextTask.title : copy.completed}
                </div>
                {nextTask && (
                  <div style={{ marginTop: 6, fontWeight: 600 }}>
                    {new Date(nextTask.scheduledEpochMs).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}
                  </div>
                )}
              </div>
            </div>

            <div className="grid">
              <div className="card">
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                  <h3 style={{ margin: 0 }}>{copy.todaySchedule}</h3>
                  <button className="btn-outline" onClick={() => setTab('tasks')}>{copy.viewAll}</button>
                </div>
                <div style={{ marginTop: 8 }}>
                  {filtered.slice(0, 6).map((t) => (
                    <div className="task-row" key={t.id}>
                      <div
                        style={{ display: 'flex', alignItems: 'center', gap: 10, cursor: 'pointer' }}
                        onClick={() => toggleTask(t.id)}
                      >
                        {t.completed ? <CheckCircle2 color="var(--emerald)" /> : <Circle color="var(--amber)" />}
                        <span style={{ textDecoration: t.completed ? 'line-through' : 'none' }}>
                          {t.title}
                        </span>
                      </div>
                      <span style={{ color: t.completed ? 'var(--emerald)' : 'var(--muted)', fontWeight: 600 }}>
                        {t.completed
                          ? copy.completed
                          : new Date(t.scheduledEpochMs).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}
                      </span>
                    </div>
                  ))}
                </div>
              </div>

              <div className="card">
                <h3 style={{ margin: 0 }}>{copy.productivity}</h3>
                <div className="bars">
                  {[52, 68, 60, 82, Math.max(pct, 30), 75, 88].map((h, idx) => (
                    <div key={idx} className={`bar ${idx % 2 === 1 ? 'alt' : ''}`} style={{ height: `${h}%` }} />
                  ))}
                </div>
              </div>
            </div>
          </>
        )}

        {tab === 'tasks' && (
          <div className="card">
            <form onSubmit={addTask} style={{ display: 'flex', gap: 8, marginBottom: 14 }}>
              <input
                className="search"
                style={{ maxWidth: 'none' }}
                placeholder={copy.addTask}
                value={newTitle}
                onChange={(e) => setNewTitle(e.target.value)}
              />
              <button className="btn" type="submit"><Plus size={16} />{copy.addTask}</button>
            </form>
            {filtered.map((t) => (
              <div className="task-row" key={t.id}>
                <div style={{ display: 'flex', alignItems: 'center', gap: 10, cursor: 'pointer' }} onClick={() => toggleTask(t.id)}>
                  {t.completed ? <CheckCircle2 color="var(--emerald)" /> : <Circle color="var(--amber)" />}
                  <div>
                    <div style={{ fontWeight: 600, textDecoration: t.completed ? 'line-through' : 'none' }}>{t.title}</div>
                    <div style={{ fontSize: 12, color: 'var(--muted)' }}>{copy.categories[t.category]}</div>
                  </div>
                </div>
                <span style={{ color: 'var(--muted)' }}>
                  {new Date(t.scheduledEpochMs).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}
                </span>
              </div>
            ))}
          </div>
        )}

        {tab === 'reports' && (
          <div className="card">
            <h2 style={{ marginTop: 0 }}>{copy.reports}</h2>
            <p>{copy.todayProgress}: <strong>{pct}%</strong> ({doneCount}/{tasks.length})</p>
            <div className="bars">
              {[45, 62, 70, 58, Math.max(pct, 25), 78, 90].map((h, i) => (
                <div key={i} className={`bar ${i % 2 === 1 ? 'alt' : ''}`} style={{ height: `${h}%` }} />
              ))}
            </div>
          </div>
        )}

        {tab === 'settings' && (
          <div className="grid">
            <div className="card">
              <h3 style={{ marginTop: 0 }}>Language / ভাষা / اللغة</h3>
              <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
                {(['bn', 'en', 'ar'] as AppLanguage[]).map((code) => (
                  <button
                    key={code}
                    className={prefs.languageCode === code ? 'btn' : 'btn-outline'}
                    onClick={() => updatePrefs({ languageCode: code })}
                  >
                    {code === 'bn' ? 'বাংলা' : code === 'ar' ? 'العربية' : 'English'}
                  </button>
                ))}
              </div>
              <h3>Voice Selection</h3>
              <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
                <button
                  className={prefs.voiceGender === 'FEMALE' ? 'btn' : 'btn-outline'}
                  onClick={() => updatePrefs({ voiceGender: 'FEMALE' })}
                >
                  Female
                </button>
                <button
                  className={prefs.voiceGender === 'MALE' ? 'btn' : 'btn-outline'}
                  onClick={() => updatePrefs({ voiceGender: 'MALE' })}
                >
                  Male
                </button>
                <button
                  className="btn-outline"
                  onClick={() => speakText(`${copy.greeting} ${copy.subtitle}`, prefs.languageCode, prefs.voiceGender)}
                >
                  <Volume2 size={16} /> {copy.voiceTest}
                </button>
              </div>
            </div>

            <div className="card">
              <h3 style={{ marginTop: 0 }}>Cloud Sync & Backup</h3>
              <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap', marginBottom: 10 }}>
                <button className="btn" onClick={handleCloudSync}><Cloud size={16} /> Sync with Google</button>
                <button className="btn-outline" onClick={handleExport}><Download size={16} /> {copy.exportJson}</button>
                <label className="btn-outline" style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}>
                  <Upload size={16} /> {copy.importJson}
                  <input type="file" accept="application/json" hidden onChange={handleImport} />
                </label>
              </div>
              {syncMsg && <div style={{ color: 'var(--primary)', fontSize: 13 }}>{syncMsg}</div>}
            </div>
          </div>
        )}

        <div className="notice">
          <strong>{copy.offlineNote}</strong>
          <br />
          {copy.browserLimitNote}
        </div>
      </main>
    </div>
  );
}
