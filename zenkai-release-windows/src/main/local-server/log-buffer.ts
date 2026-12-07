export type HelperLogLevel = "INFO" | "OK" | "WARN" | "ERR";

export interface HelperLogEntry {
  id: number;
  time: string;
  level: HelperLogLevel;
  tag: string;
  message: string;
}

const MAX_LOGS = 160;

class LocalLogBuffer {
  private entries: HelperLogEntry[] = [];
  private nextId = 1;
  private listeners = new Set<(entries: HelperLogEntry[]) => void>();

  log(level: HelperLogLevel, tag: string, message: string): void {
    const now = new Date();
    const hh = String(now.getHours()).padStart(2, "0");
    const mm = String(now.getMinutes()).padStart(2, "0");
    const ss = String(now.getSeconds()).padStart(2, "0");
    if (this.entries.length >= MAX_LOGS) {
      this.entries.shift();
    }
    this.entries.push({
      id: this.nextId++,
      time: `${hh}:${mm}:${ss}`,
      level,
      tag,
      message,
    });
    const snap = this.snapshot();
    for (const cb of this.listeners) {
      try {
        cb(snap);
      } catch {}
    }
  }

  info(tag: string, message: string): void {
    this.log("INFO", tag, message);
  }
  ok(tag: string, message: string): void {
    this.log("OK", tag, message);
  }
  warn(tag: string, message: string): void {
    this.log("WARN", tag, message);
  }
  err(tag: string, message: string): void {
    this.log("ERR", tag, message);
  }

  snapshot(): HelperLogEntry[] {
    return [...this.entries];
  }

  clear(): void {
    this.entries = [];
    for (const cb of this.listeners) {
      try {
        cb([]);
      } catch {}
    }
  }

  subscribe(cb: (entries: HelperLogEntry[]) => void): () => void {
    this.listeners.add(cb);
    return () => {
      this.listeners.delete(cb);
    };
  }
}

export const logBuffer = new LocalLogBuffer();
