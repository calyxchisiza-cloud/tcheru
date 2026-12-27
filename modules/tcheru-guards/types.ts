export type Verdict = 'green' | 'grey' | 'amber' | 'red';
export type GuardId = 'link' | 'call' | 'app' | 'money' | 'share';
export type Access = 'notifications' | 'links' | 'callerId' | 'hangUp' | 'usage' | 'overlay' | 'background';
/** 'details' opens Tcheru's page in Android settings. */
export type AccessRequest = Access | 'details';
export type Language = 'en' | 'ny';

export type GuardState = {
  language: Language;
  setupDone: boolean;
  contactName: string;
  contactNumber: string;
  guards: { id: GuardId; enabled: boolean; ready: boolean }[];
  access: Record<Access, boolean>;
  test: { call: Verdict | null; risky: boolean };
};

export type AppReport = {
  pkg: string;
  name: string;
  verdict: Verdict;
  fromStore: boolean;
  installedAt: number;
  /** The app's real icon, as a file address. */
  icon: string | null;
  isMoneyApp: boolean;
  reasons: { text: string; strong: boolean }[];
};

export type HistoryEvent = {
  id: number;
  at: number;
  guard: GuardId;
  verdict: Verdict;
  subject: string;
  detail: string;
};

export type TcheruGuards = {
  getState(): GuardState;
  setLanguage(lang: Language): void;
  setContact(name: string, number: string): void;
  setGuard(id: GuardId, on: boolean): void;
  startProtection(): void;
  refresh(): void;
  requestAccess(kind: AccessRequest): void;
  listApps(): Promise<AppReport[]>;
  getApp(pkg: string): Promise<AppReport | null>;
  setMoneyApp(pkg: string, on: boolean): void;
  isBuiltInMoneyApp(pkg: string): boolean;
  uninstall(pkg: string): void;
  dial(number: string): void;
  /** Scam websites stored on this phone. */
  getSiteList(): { count: number; updatedAt: number };
  updateSiteList(): Promise<boolean>;
  /** Checks a message, link or number and shows the result card. */
  checkText(text: string): void;
  getHistory(): Promise<HistoryEvent[]>;
  addReport(type: 'number' | 'link' | 'message', value: string, kind: string): Promise<void>;
  deleteEverything(): Promise<void>;
  testLink(): void;
  /** Returns false when a real call is in progress. */
  setTest(call: 'grey' | 'amber' | 'red' | null, risky: boolean): boolean;
};
