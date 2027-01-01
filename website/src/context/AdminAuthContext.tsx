import React, { createContext, useContext, useEffect, useState, useMemo, useRef, useCallback } from 'react';
import {
  User,
  signInWithEmailAndPassword,
  signOut,
  onAuthStateChanged,
} from 'firebase/auth';
import { doc, getDoc } from 'firebase/firestore';
import { httpsCallable } from 'firebase/functions';
import { auth, db, functions } from '../lib/firebase';
import { UserProfile } from '../types/admin';

interface AdminAuthContextType {
  currentUser: User | null;
  profile: UserProfile | null;
  isAdmin: boolean;
  isLoading: boolean;
  loginWithCredentials: (idOrEmail: string, password: string) => Promise<UserProfile>;
  logout: () => Promise<void>;
  refreshProfile: () => Promise<UserProfile | null>;
}

const AdminAuthContext = createContext<AdminAuthContextType | undefined>(undefined);

const PROFILE_CACHE_KEY = 'fleetx_admin_profile_v1';
const EMAIL_MAP_CACHE_KEY = 'fleetx_admin_email_map_v1';
const PROFILE_CACHE_TTL_MS = 10 * 60 * 1000;

interface CachedProfileEntry {
  uid: string;
  profile: UserProfile;
  cachedAt: number;
}

function readCachedProfile(uid?: string): CachedProfileEntry | null {
  try {
    const raw = sessionStorage.getItem(PROFILE_CACHE_KEY);
    if (!raw) return null;
    const parsed = JSON.parse(raw) as CachedProfileEntry;
    if (!parsed?.uid || !parsed?.profile || Date.now() - parsed.cachedAt > PROFILE_CACHE_TTL_MS) {
      return null;
    }
    if (uid && parsed.uid !== uid) return null;
    return parsed;
  } catch {
    return null;
  }
}

function writeCachedProfile(uid: string, profile: UserProfile): void {
  try {
    const entry: CachedProfileEntry = { uid, profile, cachedAt: Date.now() };
    sessionStorage.setItem(PROFILE_CACHE_KEY, JSON.stringify(entry));
  } catch {
    // ignore quota/storage errors
  }
}

function clearCachedProfile(): void {
  try {
    sessionStorage.removeItem(PROFILE_CACHE_KEY);
  } catch {
    // ignore
  }
}

function readCachedEmailForId(adminId: string): string | null {
  try {
    const raw = localStorage.getItem(EMAIL_MAP_CACHE_KEY);
    if (!raw) return null;
    const map = JSON.parse(raw) as Record<string, string>;
    return map[adminId] || null;
  } catch {
    return null;
  }
}

function writeCachedEmailForId(adminId: string, email: string): void {
  try {
    const raw = localStorage.getItem(EMAIL_MAP_CACHE_KEY);
    const map = raw ? (JSON.parse(raw) as Record<string, string>) : {};
    map[adminId] = email;
    localStorage.setItem(EMAIL_MAP_CACHE_KEY, JSON.stringify(map));
  } catch {
    // ignore
  }
}

export const AdminAuthProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const initialCache = useMemo(() => readCachedProfile(), []);
  const [currentUser, setCurrentUser] = useState<User | null>(null);
  const [profile, setProfile] = useState<UserProfile | null>(initialCache?.profile ?? null);
  const [isLoading, setIsLoading] = useState<boolean>(!initialCache?.profile);
  const inFlightProfileRef = useRef<Map<string, Promise<UserProfile | null>>>(new Map());
  const isExplicitLoginRef = useRef<boolean>(false);

  // Deduplicated Firestore user profile fetch
  const fetchAdminProfile = useCallback(async (uid: string): Promise<UserProfile | null> => {
    const existing = inFlightProfileRef.current.get(uid);
    if (existing) return existing;

    const promise = (async () => {
      try {
        const userDocRef = doc(db, 'users', uid);
        const userSnap = await getDoc(userDocRef);

        if (!userSnap.exists()) {
          console.warn(`[AdminAuth] User document for ${uid} does not exist in Firestore.`);
          return null;
        }

        const data = userSnap.data();
        const userProfile: UserProfile = {
          uid,
          customId: data.customId || '',
          name: data.name || 'Administrator',
          email: data.email || '',
          role: data.role || 'STUDENT',
          assignedBusId: data.assignedBusId || null,
          active: Boolean(data.active),
        };

        if (userProfile.role === 'ADMIN' && userProfile.active) {
          writeCachedProfile(uid, userProfile);
        }
        return userProfile;
      } catch (err) {
        console.error('[AdminAuth] Error fetching user profile:', err);
        return null;
      } finally {
        inFlightProfileRef.current.delete(uid);
      }
    })();

    inFlightProfileRef.current.set(uid, promise);
    return promise;
  }, []);

  useEffect(() => {
    const unsubscribe = onAuthStateChanged(auth, async (firebaseUser) => {
      if (firebaseUser) {
        setCurrentUser(firebaseUser);
        // If loginWithCredentials is actively handling this sign-in, avoid duplicate getDoc & loading flash
        if (isExplicitLoginRef.current) {
          return;
        }

        const cached = readCachedProfile(firebaseUser.uid);
        if (cached) {
          setProfile(cached.profile);
          setIsLoading(false);
          // Silently revalidate in the background
          fetchAdminProfile(firebaseUser.uid).then((fresh) => {
            if (fresh && fresh.role === 'ADMIN' && fresh.active) {
              setProfile(fresh);
            } else if (fresh !== null) {
              clearCachedProfile();
              setProfile(null);
            }
          });
          return;
        }

        setIsLoading(true);
        const p = await fetchAdminProfile(firebaseUser.uid);
        if (p && p.role === 'ADMIN' && p.active) {
          setProfile(p);
        } else {
          clearCachedProfile();
          setProfile(null);
        }
      } else {
        clearCachedProfile();
        setCurrentUser(null);
        setProfile(null);
      }
      setIsLoading(false);
    });

    return () => unsubscribe();
  }, [fetchAdminProfile]);

  const resolveAdminEmail = async (cleanInput: string, forceRefresh = false): Promise<string> => {
    if (cleanInput.includes('@')) return cleanInput;
    if (!forceRefresh) {
      const cachedEmail = readCachedEmailForId(cleanInput);
      if (cachedEmail) return cachedEmail;
    }
    try {
      const resolveFn = httpsCallable<{ adminId: string }, { email: string }>(functions, 'resolveAdminLogin');
      const res = await resolveFn({ adminId: cleanInput });
      if (res.data && res.data.email) {
        writeCachedEmailForId(cleanInput, res.data.email);
        return res.data.email;
      }
      return `${cleanInput}@collegebus.internal`;
    } catch (err: unknown) {
      const message = err instanceof Error ? err.message : '';
      if (message.includes('deactivated')) {
        throw new Error('Account is deactivated. Contact Administrator.');
      }
      if (message.includes('ADMIN privileges')) {
        throw new Error('Unauthorized: Account does not have ADMIN privileges.');
      }
      return `${cleanInput}@collegebus.internal`;
    }
  };

  const loginWithCredentials = async (idOrEmail: string, password: string): Promise<UserProfile> => {
    const cleanInput = idOrEmail.trim().toLowerCase();
    const cleanPassword = password.trim();

    if (!cleanInput || !cleanPassword) {
      throw new Error('Please provide both Staff ID / Email and password.');
    }

    isExplicitLoginRef.current = true;
    try {
      let authEmail = await resolveAdminEmail(cleanInput);
      let cred;
      try {
        cred = await signInWithEmailAndPassword(auth, authEmail, cleanPassword);
      } catch (signInErr: unknown) {
        const code = (signInErr as { code?: string })?.code || '';
        const usedCache = !cleanInput.includes('@') && Boolean(readCachedEmailForId(cleanInput));
        if (usedCache && (code === 'auth/user-not-found' || code === 'auth/invalid-credential')) {
          authEmail = await resolveAdminEmail(cleanInput, true);
          cred = await signInWithEmailAndPassword(auth, authEmail, cleanPassword);
        } else {
          throw signInErr;
        }
      }

      // Kick off dashboard chunk prefetch in parallel with profile verification
      import('../layouts/AdminLayout').catch(() => {});
      import('../pages/admin/AdminDashboard').catch(() => {});

      const uid = cred.user.uid;
      const userProfile = await fetchAdminProfile(uid);

      if (!userProfile) {
        await signOut(auth);
        clearCachedProfile();
        throw new Error('Account record not found. Please contact administration.');
      }

      if (userProfile.role !== 'ADMIN') {
        await signOut(auth);
        clearCachedProfile();
        throw new Error('Access Denied: This portal is restricted to authorized Administrators.');
      }

      if (!userProfile.active) {
        await signOut(auth);
        clearCachedProfile();
        throw new Error('Account is deactivated. Contact Administrator.');
      }

      if (!cleanInput.includes('@') && userProfile.email) {
        writeCachedEmailForId(cleanInput, userProfile.email);
      }

      setProfile(userProfile);
      setCurrentUser(cred.user);
      setIsLoading(false);
      return userProfile;
    } finally {
      isExplicitLoginRef.current = false;
    }
  };

  const logout = async () => {
    clearCachedProfile();
    await signOut(auth);
    setCurrentUser(null);
    setProfile(null);
  };

  const refreshProfile = async (): Promise<UserProfile | null> => {
    if (!auth.currentUser) return null;
    const p = await fetchAdminProfile(auth.currentUser.uid);
    setProfile(p);
    return p;
  };

  const isAdmin = useMemo(() => {
    return Boolean(profile && profile.role === 'ADMIN' && profile.active);
  }, [profile]);

  return (
    <AdminAuthContext.Provider
      value={{
        currentUser,
        profile,
        isAdmin,
        isLoading,
        loginWithCredentials,
        logout,
        refreshProfile,
      }}
    >
      {children}
    </AdminAuthContext.Provider>
  );
};

export const useAdminAuth = (): AdminAuthContextType => {
  const context = useContext(AdminAuthContext);
  if (!context) {
    throw new Error('useAdminAuth must be used within an AdminAuthProvider');
  }
  return context;
};
