import { describe, expect, it } from 'vitest';
import { LEVEL_LOCK_ENABLED, emptyProgress, isUnlocked, lockReason } from './progression';

describe('progression', () => {
  it.skipIf(LEVEL_LOCK_ENABLED)('every level is open while locking is off', () => {
    const p = emptyProgress();
    for (const mode of ['CLASSIC', 'BOT_CHALLENGE'] as const) {
      for (const difficulty of ['EASY', 'MEDIUM', 'HARD'] as const) {
        expect(isUnlocked(p, mode, difficulty)).toBe(true);
        expect(lockReason(p, mode, difficulty)).toBeNull();
      }
    }
  });

  it.runIf(LEVEL_LOCK_ENABLED)('only Easy is unlocked at the start', () => {
    const p = emptyProgress();
    expect(isUnlocked(p, 'CLASSIC', 'EASY')).toBe(true);
    expect(isUnlocked(p, 'CLASSIC', 'MEDIUM')).toBe(false);
    expect(isUnlocked(p, 'CLASSIC', 'HARD')).toBe(false);
    expect(lockReason(p, 'CLASSIC', 'MEDIUM')).toBe('Play Easy 0/3 times to unlock');
  });

  it.runIf(LEVEL_LOCK_ENABLED)('unlocks Medium after 3 Easy plays and Hard after 5 Medium plays, per mode', () => {
    const p = emptyProgress();
    p.CLASSIC.EASY = 3;
    p.CLASSIC.MEDIUM = 4;
    expect(isUnlocked(p, 'CLASSIC', 'MEDIUM')).toBe(true);
    expect(isUnlocked(p, 'CLASSIC', 'HARD')).toBe(false);
    expect(lockReason(p, 'CLASSIC', 'HARD')).toBe('Play Medium 4/5 times to unlock');
    expect(isUnlocked(p, 'BOT_CHALLENGE', 'MEDIUM')).toBe(false);
    p.CLASSIC.MEDIUM = 5;
    expect(isUnlocked(p, 'CLASSIC', 'HARD')).toBe(true);
    expect(lockReason(p, 'CLASSIC', 'HARD')).toBeNull();
  });
});
