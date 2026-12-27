import type { Access, GuardId, GuardState, HistoryEvent } from '@guards';
import type { IconName } from '@/components/icon';
import type { PetalState } from '@/components/rosette';

export const needs: Record<GuardId, Access[]> = {
  link: ['links'],
  call: ['callerId', 'overlay'],
  app: ['notifications'],
  money: ['usage', 'overlay'],
  share: [],
};

export const guardIcon: Record<GuardId, IconName> = {
  link: 'link', call: 'phone', app: 'layout-grid', money: 'wallet', share: 'message-square-text',
};

export const missing = (state: GuardState, id: GuardId) => needs[id].find((a) => !state.access[a]);

export const isWarning = (e: { verdict: HistoryEvent['verdict'] }) => e.verdict === 'amber' || e.verdict === 'red';

export function summary(state: GuardState) {
  const total = state.guards.length;
  const on = state.guards.filter((g) => g.enabled && g.ready).length;
  const broken = state.guards.some((g) => g.enabled && !g.ready);
  return { total, on, status: broken ? 'broken' : on === total ? 'on' : 'part' } as const;
}

/** What each petal shows. During setup nothing is enabled yet, so go by what has been allowed. */
export function petalStates(state: GuardState, inSetup = false) {
  return Object.fromEntries(
    state.guards.map((g): [GuardId, PetalState] => {
      if (inSetup) return [g.id, needs[g.id].every((a) => state.access[a]) ? 'on' : 'off'];
      return [g.id, !g.enabled ? 'off' : g.ready ? 'on' : 'broken'];
    }),
  ) as Record<GuardId, PetalState>;
}
