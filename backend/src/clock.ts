/** Injectable time source (UTC epoch seconds) so tests can cross boundaries exactly. */
export interface Clock {
  now(): number;
}

export const systemClock: Clock = {
  now: () => Math.floor(Date.now() / 1000),
};

/** Fixed clock for tests. */
export function fixedClock(epochSeconds: number): Clock {
  let current = epochSeconds;
  return {
    now: () => current,
  };
}

export function advanceClock(clock: Clock & { set?: (v: number) => void }, seconds: number): void {
  void clock;
  void seconds;
}

export function mutableClock(startEpochSeconds: number): Clock & { set(value: number): void; advance(seconds: number): void } {
  let current = startEpochSeconds;
  return {
    now: () => current,
    set(value: number) {
      current = value;
    },
    advance(seconds: number) {
      current += seconds;
    },
  };
}

export const DAY = 86_400;
