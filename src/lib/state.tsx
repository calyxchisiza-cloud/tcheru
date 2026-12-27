import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';
import { useFocusEffect } from 'expo-router';
import { AppState } from 'react-native';

import Guards, { type GuardState, type HistoryEvent } from '@guards';
import { translate, type StringKey } from '@/lib/strings';

type Value = { state: GuardState; reload: () => void };

const Context = createContext<Value | null>(null);

export function GuardProvider({ children }: { children: ReactNode }) {
  const [state, setState] = useState(() => Guards.getState());
  const reload = useCallback(() => setState(Guards.getState()), []);

  // Permissions are granted in Android's own screens, so read them again on every return.
  useEffect(() => {
    Guards.refresh();
    const sub = AppState.addEventListener('change', (s) => {
      if (s !== 'active') return;
      reload();
      Guards.refresh();
    });
    return () => sub.remove();
  }, [reload]);

  const value = useMemo(() => ({ state, reload }), [state, reload]);
  return <Context.Provider value={value}>{children}</Context.Provider>;
}

export function useGuards() {
  const value = useContext(Context);
  if (!value) throw new Error('useGuards needs GuardProvider');
  return value;
}

export function useT() {
  const lang = useGuards().state.language;
  return useCallback((key: StringKey, a?: string | number, b?: string | number) => translate(lang, key, a, b), [lang]);
}

/** Read when the screen is shown and when the app returns, because warnings happen while it is closed. */
export function useHistory() {
  const [events, setEvents] = useState<HistoryEvent[] | null>(null);
  const [readAt, setReadAt] = useState(0);
  const [failed, setFailed] = useState(false);
  useFocusEffect(
    useCallback(() => {
      let live = true;
      const read = () =>
        Guards.getHistory()
          .then((e) => {
            if (!live) return;
            setEvents(e);
            setReadAt(Date.now());
          })
          .catch(() => live && setFailed(true));
      read();
      const sub = AppState.addEventListener('change', (s) => s === 'active' && read());
      return () => {
        live = false;
        sub.remove();
      };
    }, []),
  );
  return { events, readAt, failed };
}
