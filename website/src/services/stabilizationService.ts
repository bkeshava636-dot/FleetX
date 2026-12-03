import { doc, onSnapshot, setDoc } from 'firebase/firestore';
import { db } from '../lib/firebase';

export interface StabilizationWindowConfig {
  enabled: boolean;
  allocationId?: string;
  academicYear?: string;
  startedAt?: number;
  endsAt?: number;
  durationDays?: number;
  updatedAt?: number;
  updatedBy?: string;
}

const STABILIZATION_DOC_REF = () => doc(db, 'operating_schedule', 'stabilization_window');

export function subscribeToStabilizationWindow(
  onData: (config: StabilizationWindowConfig | null) => void,
  onError?: (err: Error) => void
): () => void {
  return onSnapshot(
    STABILIZATION_DOC_REF(),
    (snap) => {
      if (!snap.exists()) {
        onData(null);
        return;
      }
      onData(snap.data() as StabilizationWindowConfig);
    },
    (err) => {
      if (onError) onError(err);
    }
  );
}

export async function activateStabilizationWindow(params: {
  durationDays: 14 | 30;
  allocationId?: string;
  academicYear?: string;
  updatedBy: string;
}): Promise<void> {
  const now = Date.now();
  await setDoc(STABILIZATION_DOC_REF(), {
    enabled: true,
    allocationId: params.allocationId || '',
    academicYear: params.academicYear || '',
    startedAt: now,
    endsAt: now + params.durationDays * 24 * 60 * 60 * 1000,
    durationDays: params.durationDays,
    updatedAt: now,
    updatedBy: params.updatedBy,
  });
}

export async function deactivateStabilizationWindow(updatedBy: string): Promise<void> {
  const now = Date.now();
  await setDoc(
    STABILIZATION_DOC_REF(),
    {
      enabled: false,
      endsAt: now,
      updatedAt: now,
      updatedBy,
    },
    { merge: true }
  );
}
