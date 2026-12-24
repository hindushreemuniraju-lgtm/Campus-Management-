export type RuntimePlatform = 'web' | 'capacitor';

interface CapacitorGlobal {
  isNativePlatform?: () => boolean;
  getPlatform?: () => string;
}

export function getRuntimePlatform(): RuntimePlatform {
  const cap = (window as unknown as { Capacitor?: CapacitorGlobal }).Capacitor;
  if (cap?.isNativePlatform?.()) {
    return 'capacitor';
  }
  return 'web';
}

export interface PushNotificationRegistration {
  supported: boolean;
  platform: RuntimePlatform;
  registerPlaceholder: () => Promise<{ status: 'DEFERRED_TO_PHASE_10' }>;
}

/**
 * Platform-independent push notification readiness bridge.
 * Native FCM/APNs & Web Push wiring will be activated in Phases 10 and 13.
 */
export function getPushNotificationBridge(): PushNotificationRegistration {
  const platform = getRuntimePlatform();
  const supported = platform === 'capacitor' || (typeof window !== 'undefined' && 'Notification' in window);
  return {
    supported,
    platform,
    registerPlaceholder: async () => ({ status: 'DEFERRED_TO_PHASE_10' }),
  };
}
