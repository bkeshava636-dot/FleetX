import {
  collection,
  doc,
  setDoc,
  updateDoc,
  onSnapshot,
  QuerySnapshot,
  DocumentData,
} from 'firebase/firestore';
import { db } from '../lib/firebase';
import { MasterStop } from '../types/admin';
import { checkStopHasCoordinates } from './routesService';

export function normalizeStopName(name: string): string {
  return String(name || '')
    .trim()
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, ' ')
    .trim();
}

export function makeMasterStopId(name: string): string {
  const norm = normalizeStopName(name);
  const slug = norm
    .toUpperCase()
    .replace(/[^A-Z0-9]+/g, '-')
    .replace(/^-+|-+$/g, '');
  return `MSTOP-${slug || 'STOP'}`;
}

export function parseMasterStopDoc(docId: string, data: DocumentData): MasterStop {
  const lat = typeof data.latitude === 'number' ? data.latitude : Number(data.latitude) || 0;
  const lng = typeof data.longitude === 'number' ? data.longitude : Number(data.longitude) || 0;
  return {
    stopId: String(data.stopId || docId),
    name: String(data.name || docId),
    normalizedName: String(data.normalizedName || normalizeStopName(data.name || docId)),
    aliases: Array.isArray(data.aliases) ? data.aliases.map(String) : [],
    legacyStopIds: Array.isArray(data.legacyStopIds) ? data.legacyStopIds.map(String) : [],
    latitude: lat,
    longitude: lng,
    address: String(data.address || ''),
    active: data.active !== false,
    needsReview: Boolean(data.needsReview),
    reviewReason: data.reviewReason ?? null,
    createdAt: Number(data.createdAt) || Date.now(),
    updatedAt: Number(data.updatedAt) || Date.now(),
  };
}

export function subscribeToMasterStops(
  onData: (stops: MasterStop[]) => void,
  onError?: (err: Error) => void
): () => void {
  const stopsRef = collection(db, 'stops');
  return onSnapshot(
    stopsRef,
    (snapshot: QuerySnapshot<DocumentData>) => {
      const list = snapshot.docs
        .map((d) => parseMasterStopDoc(d.id, d.data()))
        .sort((a, b) => a.name.localeCompare(b.name));
      onData(list);
    },
    (err) => {
      if (onError) onError(err);
    }
  );
}

export async function saveMasterStop(
  input: {
    stopId?: string;
    name: string;
    aliases?: string[];
    latitude: number;
    longitude: number;
    address?: string;
    active?: boolean;
  },
  existingStops: MasterStop[]
): Promise<MasterStop> {
  const cleanName = input.name.trim();
  if (cleanName.length < 2) {
    throw new Error('Stop name must be at least 2 characters.');
  }
  const norm = normalizeStopName(cleanName);
  const now = Date.now();
  const hasCoords = checkStopHasCoordinates({
    latitude: input.latitude,
    longitude: input.longitude,
    visibleOnMap: true,
  });

  if (input.stopId) {
    const ref = doc(db, 'stops', input.stopId);
    const patch = {
      name: cleanName,
      normalizedName: norm,
      aliases: (input.aliases || []).map((a) => a.trim()).filter(Boolean),
      latitude: hasCoords ? Number(input.latitude) : 0,
      longitude: hasCoords ? Number(input.longitude) : 0,
      address: (input.address || '').trim(),
      active: input.active !== false,
      needsReview: !hasCoords,
      reviewReason: hasCoords ? null : 'MISSING_COORDINATES',
      updatedAt: now,
    };
    await updateDoc(ref, patch);
    const prev = existingStops.find((s) => s.stopId === input.stopId);
    return {
      ...(prev || { stopId: input.stopId, createdAt: now }),
      ...patch,
      stopId: input.stopId,
    };
  }

  // Prevent accidental duplicate normalized name creation
  const dup = existingStops.find((s) => s.normalizedName === norm);
  if (dup) {
    throw new Error(`Master stop "${dup.name}" (${dup.stopId}) already exists.`);
  }

  let candidateId = makeMasterStopId(cleanName);
  let suffix = 2;
  const ids = new Set(existingStops.map((s) => s.stopId));
  while (ids.has(candidateId)) {
    candidateId = `${makeMasterStopId(cleanName)}-${suffix++}`;
  }

  const record: MasterStop = {
    stopId: candidateId,
    name: cleanName,
    normalizedName: norm,
    aliases: (input.aliases || []).map((a) => a.trim()).filter(Boolean),
    legacyStopIds: [],
    latitude: hasCoords ? Number(input.latitude) : 0,
    longitude: hasCoords ? Number(input.longitude) : 0,
    address: (input.address || '').trim(),
    active: input.active !== false,
    needsReview: !hasCoords,
    reviewReason: hasCoords ? null : 'MISSING_COORDINATES',
    createdAt: now,
    updatedAt: now,
  };

  await setDoc(doc(db, 'stops', candidateId), record);
  return record;
}
