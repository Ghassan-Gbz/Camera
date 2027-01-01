import {
  AppSettings,
  ConnectionHistoryEntry,
  DEFAULT_SETTINGS,
  PairedDevice,
} from './protocol';

const SETTINGS_KEY = 'gbz_spycamera_settings_v1';
const PAIRED_KEY = 'gbz_spycamera_paired_v1';
const HISTORY_KEY = 'gbz_spycamera_history_v1';

export function loadSettings(): AppSettings {
  try {
    const raw = localStorage.getItem(SETTINGS_KEY);
    if (!raw) return DEFAULT_SETTINGS;
    return { ...DEFAULT_SETTINGS, ...JSON.parse(raw) };
  } catch {
    return DEFAULT_SETTINGS;
  }
}

export function saveSettings(settings: AppSettings): void {
  try {
    localStorage.setItem(SETTINGS_KEY, JSON.stringify(settings));
  } catch {
    // ignore storage quota errors
  }
}

export function loadPairedDevices(): PairedDevice[] {
  try {
    const raw = localStorage.getItem(PAIRED_KEY);
    if (!raw) return [];
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed) ? parsed : [];
  } catch {
    return [];
  }
}

export function savePairedDevices(devices: PairedDevice[]): void {
  try {
    localStorage.setItem(PAIRED_KEY, JSON.stringify(devices.slice(0, 20)));
  } catch {
    // ignore storage quota errors
  }
}

export function loadConnectionHistory(): ConnectionHistoryEntry[] {
  try {
    const raw = localStorage.getItem(HISTORY_KEY);
    if (!raw) return [];
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed) ? parsed : [];
  } catch {
    return [];
  }
}

export function saveConnectionHistory(entries: ConnectionHistoryEntry[]): void {
  try {
    localStorage.setItem(HISTORY_KEY, JSON.stringify(entries.slice(0, 50)));
  } catch {
    // ignore storage quota errors
  }
}
