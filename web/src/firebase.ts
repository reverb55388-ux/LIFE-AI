import { initializeApp } from 'firebase/app';
import { getAuth, GoogleAuthProvider, signInWithPopup, signOut } from 'firebase/auth';
import { collection, doc, getDocs, getFirestore, serverTimestamp, setDoc } from 'firebase/firestore';
import { LifeAiTask } from './types';

const firebaseConfig = {
  apiKey: import.meta.env.VITE_FIREBASE_API_KEY || '',
  authDomain: import.meta.env.VITE_FIREBASE_AUTH_DOMAIN || 'gen-lang-client-0747091576.firebaseapp.com',
  projectId: import.meta.env.VITE_FIREBASE_PROJECT_ID || 'gen-lang-client-0747091576',
  appId: import.meta.env.VITE_FIREBASE_APP_ID || ''
};

const DATABASE_ID = import.meta.env.VITE_FIRESTORE_DATABASE_ID || 'ai-studio-android-lifeaicr-b7f1c75e-2bf8-44ac-9b12-e36c2369e77a';

const isConfigured = Boolean(firebaseConfig.apiKey && firebaseConfig.appId);
const app = isConfigured ? initializeApp(firebaseConfig) : null;

export const auth = app ? getAuth(app) : null;
export const db = app ? getFirestore(app, DATABASE_ID) : null;

export async function webSignInWithGoogle(): Promise<string | null> {
  if (!auth) throw new Error('Configure web/.env using Firebase Console Web App config to enable cloud sync.');
  const res = await signInWithPopup(auth, new GoogleAuthProvider());
  return res.user.uid;
}

export async function webSignOut(): Promise<void> {
  if (!auth) return;
  await signOut(auth);
}

export async function syncTasksToFirestore(tasks: LifeAiTask[]): Promise<LifeAiTask[]> {
  if (!auth?.currentUser || !db) throw new Error('Sign in with Google first.');
  const uid = auth.currentUser.uid;
  const colRef = collection(db, 'users', uid, 'tasks');

  // Push local tasks
  for (const t of tasks) {
    await setDoc(
      doc(colRef, t.id),
      {
        userId: uid,
        title: t.title.slice(0, 160),
        description: t.description.slice(0, 1000),
        category: t.category,
        priority: t.priority,
        scheduledEpochMs: t.scheduledEpochMs,
        durationMinutes: t.durationMinutes,
        completed: t.completed,
        reminderType: t.reminderType,
        repeatRule: t.repeatRule,
        clientUpdatedAtMs: t.clientUpdatedAtMs,
        deleted: t.deleted,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp()
      },
      { merge: true }
    );
  }

  // Pull & merge LWW
  const snap = await getDocs(colRef);
  const merged = new Map<string, LifeAiTask>(tasks.map((t) => [t.id, t]));
  snap.forEach((d) => {
    const data = d.data() as Omit<LifeAiTask, 'id'>;
    const local = merged.get(d.id);
    if (!local || (data.clientUpdatedAtMs || 0) > local.clientUpdatedAtMs) {
      merged.set(d.id, { ...data, id: d.id });
    }
  });
  return Array.from(merged.values()).filter((t) => !t.deleted);
}
