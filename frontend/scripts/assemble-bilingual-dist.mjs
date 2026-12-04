import { cpSync, existsSync, mkdirSync, readFileSync } from 'node:fs';
import { dirname, resolve } from 'node:path';
import { execFileSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';

if (process.env.SKIP_BILINGUAL_POSTBUILD === '1') {
  process.exit(0);
}

const scriptDir = dirname(fileURLToPath(import.meta.url));
const englishFrontendDir = resolve(scriptDir, '..');
const repoRoot = resolve(englishFrontendDir, '..');
const chineseFrontendDir = resolve(repoRoot, 'cn', 'frontend');
const chinesePackageJson = resolve(chineseFrontendDir, 'package.json');

// Skip when building frontend standalone (e.g. inside Docker single-stage context).
if (!existsSync(chinesePackageJson)) {
  process.exit(0);
}

function needsInstall(dir) {
  const nodeModulesDir = resolve(dir, 'node_modules');
  const lockFile = resolve(dir, 'package-lock.json');
  const installedLockFile = resolve(nodeModulesDir, '.package-lock.json');
  if (!existsSync(nodeModulesDir) || !existsSync(installedLockFile)) {
    return true;
  }
  if (!existsSync(lockFile)) {
    return false;
  }
  try {
    const expected = JSON.parse(readFileSync(lockFile, 'utf8'));
    const actual = JSON.parse(readFileSync(installedLockFile, 'utf8'));
    return JSON.stringify(expected.packages ?? {}) !== JSON.stringify(actual.packages ?? {});
  } catch {
    return true;
  }
}

const npmBin = process.platform === 'win32' ? 'npm.cmd' : 'npm';
const execOptions = {
  stdio: 'inherit',
  cwd: repoRoot,
  shell: process.platform === 'win32',
};

if (needsInstall(chineseFrontendDir)) {
  execFileSync(npmBin, ['--prefix', chineseFrontendDir, 'ci'], execOptions);
}
execFileSync(npmBin, ['--prefix', chineseFrontendDir, 'run', 'build'], execOptions);

const englishDist = resolve(englishFrontendDir, 'dist');
const targets = [
  [resolve(chineseFrontendDir, 'dist'), resolve(englishDist, 'cn')],
  [resolve(repoRoot, 'demo'), resolve(englishDist, 'demo')],
  [resolve(repoRoot, 'cn', 'demo'), resolve(englishDist, 'cn', 'demo')],
];

for (const [src, dest] of targets) {
  if (!existsSync(src)) {
    throw new Error(`Missing bilingual source directory: ${src}`);
  }
  mkdirSync(dest, { recursive: true });
  cpSync(src, dest, { recursive: true, force: true });
}

for (const requiredFile of [
  resolve(englishDist, 'index.html'),
  resolve(englishDist, 'cn', 'index.html'),
  resolve(englishDist, 'demo', 'index.html'),
  resolve(englishDist, 'cn', 'demo', 'index.html'),
]) {
  if (!existsSync(requiredFile)) {
    throw new Error(`Missing bilingual bundle output: ${requiredFile}`);
  }
}
