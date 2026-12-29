import type { Options } from '@wdio/types';
import { execFileSync } from 'node:child_process';
import { mkdirSync, writeFileSync } from 'node:fs';

export type E2ePlatform = 'android' | 'ios';

export const REPO_ROOT = new URL('../', import.meta.url).pathname;
export const artifactsFor = (p: E2ePlatform): string => `${REPO_ROOT}build/e2e/${p}/`;

// One id per `npm run e2e:*` invocation: the launcher sets it before spawning workers, which inherit it.
process.env.E2E_RUN_ID ??= new Date().toISOString().replace(/[-:]/g, '').replace(/\..*/, '');
const failuresDir = (p: E2ePlatform): string => `${artifactsFor(p)}failures/${process.env.E2E_RUN_ID}/`;
const serial = process.env.ANDROID_SERIAL ?? 'emulator-5554';
let failureIndex = 0;

function adb(args: string[]): string {
  try {
    return execFileSync('adb', ['-s', serial, ...args], { encoding: 'utf8', timeout: 20_000, maxBuffer: 32 * 1024 * 1024 }).trim();
  } catch (e) {
    return `<adb failed: ${(e as Error).message.split('\n')[0]}>`;
  }
}

/** Shared runner config; platform files spread this and add `services`, `capabilities`, `port`. */
export function sharedConfig(platform: E2ePlatform): Options.Testrunner {
  mkdirSync(artifactsFor(platform), { recursive: true });
  return {
    runner: 'local',
    specs: ['./specs/smoke/**/*.e2e.ts'],
    maxInstances: 1,
    logLevel: 'warn',
    outputDir: artifactsFor(platform),
    waitforTimeout: 15_000,
    connectionRetryTimeout: 180_000,
    connectionRetryCount: 1,
    framework: 'mocha',
    reporters: ['spec'],
    mochaOpts: { ui: 'bdd', timeout: 240_000 },
    // Failure evidence: every failed test keeps screenshot + page source (+ logcat tail on Android) under
    // build/e2e/<platform>/failures/<run-id>/, with names no later run can overwrite.
    afterTest: async (test: { title: string; parent?: string }, _ctx: unknown, result: { passed: boolean }) => {
      if (result.passed) return;
      failureIndex += 1;
      const dir = failuresDir(platform);
      mkdirSync(dir, { recursive: true });
      const title = `${test.parent ?? 'suite'}_${test.title}`.replace(/[^a-zA-Z0-9._-]+/g, '_').slice(0, 100);
      const name = `${title}_${String(failureIndex).padStart(2, '0')}_${Date.now()}`;
      try {
        await browser.saveScreenshot(`${dir}${name}.png`);
      } catch (e) {
        writeFileSync(`${dir}${name}.screenshot-error.txt`, String(e));
      }
      try {
        writeFileSync(`${dir}${name}.xml`, await browser.getPageSource());
      } catch (e) {
        writeFileSync(`${dir}${name}.source-error.txt`, String(e));
      }
      if (platform === 'android') writeFileSync(`${dir}${name}.logcat.txt`, adb(['logcat', '-d', '-t', '1500']));
    },
  } as Options.Testrunner;
}
