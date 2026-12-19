import express from 'express';
import fs from 'fs';
import path from 'path';
import JSZip from 'jszip';
import { fileURLToPath } from 'url';
import { createServer as createViteServer } from 'vite';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const ANDROID_ROOT = path.resolve(__dirname, 'android-project');
const PORT = 3000;

interface FileEntry {
  path: string;
  size: number;
  category: string;
}

function classifyPath(relPath: string): string {
  if (relPath.startsWith('.github/')) return 'ci';
  if (relPath.includes('/test/')) return 'test';
  if (relPath.endsWith('.kt')) return 'kotlin';
  if (relPath.endsWith('.xml')) return 'xml';
  if (relPath.endsWith('.kts') || relPath.endsWith('.toml') || relPath.endsWith('.properties') || relPath.endsWith('.pro')) return 'gradle';
  if (relPath.endsWith('.md')) return 'docs';
  return 'config';
}

function collectFiles(dir: string, baseDir: string = dir): FileEntry[] {
  if (!fs.existsSync(dir)) return [];
  const entries = fs.readdirSync(dir, { withFileTypes: true });
  const results: FileEntry[] = [];
  for (const entry of entries) {
    const full = path.join(dir, entry.name);
    if (entry.isDirectory()) {
      results.push(...collectFiles(full, baseDir));
    } else if (entry.isFile()) {
      const rel = path.relative(baseDir, full).replace(/\\/g, '/');
      const stats = fs.statSync(full);
      results.push({ path: rel, size: stats.size, category: classifyPath(rel) });
    }
  }
  return results.sort((a, b) => a.path.localeCompare(b.path));
}

function resolveSafeAndroidPath(relPath: string): string | null {
  if (!relPath || relPath.includes('\0')) return null;
  const resolved = path.resolve(ANDROID_ROOT, relPath);
  if (!resolved.startsWith(ANDROID_ROOT + path.sep)) return null;
  return resolved;
}

async function startServer() {
  const app = express();

  app.get('/api/files', (_req, res) => {
    try {
      const files = collectFiles(ANDROID_ROOT);
      const totalBytes = files.reduce((sum, f) => sum + f.size, 0);
      res.json({
        projectName: 'MIRA-TV-Launcher',
        packageId: 'com.mokhalad.miratvlauncher',
        fileCount: files.length,
        totalBytes,
        files,
      });
    } catch (err) {
      res.status(500).json({ error: err instanceof Error ? err.message : 'Failed to list files' });
    }
  });

  app.get('/api/file', (req, res) => {
    const relPath = typeof req.query.path === 'string' ? req.query.path : '';
    const safePath = resolveSafeAndroidPath(relPath);
    if (!safePath || !fs.existsSync(safePath) || !fs.statSync(safePath).isFile()) {
      res.status(404).json({ error: 'File not found' });
      return;
    }
    try {
      const content = fs.readFileSync(safePath, 'utf-8');
      res.json({ path: relPath, content, bytes: Buffer.byteLength(content, 'utf-8') });
    } catch (err) {
      res.status(500).json({ error: err instanceof Error ? err.message : 'Failed to read file' });
    }
  });

  app.get('/api/download-project', async (_req, res) => {
    try {
      const zip = new JSZip();
      const rootFolder = zip.folder('MIRA-TV-Launcher');
      const files = collectFiles(ANDROID_ROOT);
      for (const file of files) {
        const fullPath = path.join(ANDROID_ROOT, file.path);
        const content = fs.readFileSync(fullPath);
        rootFolder?.file(file.path, content);
      }
      const buffer = await zip.generateAsync({ type: 'nodebuffer', compression: 'DEFLATE' });
      res.setHeader('Content-Type', 'application/zip');
      res.setHeader('Content-Disposition', 'attachment; filename="MIRA-TV-Launcher-Android-Project.zip"');
      res.setHeader('Content-Length', String(buffer.length));
      res.send(buffer);
    } catch (err) {
      res.status(500).json({ error: err instanceof Error ? err.message : 'Failed to build ZIP archive' });
    }
  });

  const isProd = process.env.NODE_ENV === 'production';
  if (!isProd) {
    const vite = await createViteServer({
      server: { middlewareMode: true },
      appType: 'spa',
    });
    app.use(vite.middlewares);
  } else {
    const distDir = path.resolve(__dirname, 'dist');
    app.use(express.static(distDir));
    app.get('*', (_req, res) => {
      res.sendFile(path.join(distDir, 'index.html'));
    });
  }

  app.listen(PORT, '0.0.0.0', () => {
    console.log(`MIRA TV Launcher Explorer server running on http://localhost:${PORT}`);
  });
}

startServer();
