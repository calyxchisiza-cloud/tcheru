import { requireNativeModule } from 'expo';

import type { TcheruGuards } from './types';

export * from './types';

/** The real guards. There is no stand-in: without them the app must not pretend to protect anyone. */
export default requireNativeModule<TcheruGuards>('TcheruGuards');
