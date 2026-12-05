import express from 'express';
import fs from 'fs';
import path from 'path';
import zlib from 'zlib';
import { createServer as createViteServer } from 'vite';

const app = express();
const PORT = 3000;
const ARTDROID_DIR = path.resolve(process.cwd(), 'ArtDroid');

interface FileEntry {
  path: string;
  size: number;
  ext: string;
}

function walkFiles(dir: string, baseDir: string, out: FileEntry[] = []): FileEntry[] {
  if (!fs.existsSync(dir)) return out;
  const entries = fs.readdirSync(dir, { withFileTypes: true }).sort((a, b) => {
    if (a.isDirectory() !== b.isDirectory()) return a.isDirectory() ? -1 : 1;
    return a.name.localeCompare(b.name);
  });
  for (const entry of entries) {
    const full = path.join(dir, entry.name);
    if (entry.isDirectory()) {
      walkFiles(full, baseDir, out);
    } else {
      const rel = path.relative(baseDir, full).replace(/\\/g, '/');
      const stat = fs.statSync(full);
      out.push({
        path: rel,
        size: stat.size,
        ext: path.extname(entry.name).toLowerCase(),
      });
    }
  }
  return out;
}

// Pure-Node CRC32 + ZIP builder (no external dependency required)
const crcTable = new Uint32Array(256);
for (let n = 0; n < 256; n++) {
  let c = n;
  for (let k = 0; k < 8; k++) c = (c & 1) ? (0xedb88320 ^ (c >>> 1)) : (c >>> 1);
  crcTable[n] = c >>> 0;
}
function crc32(buf: Buffer): number {
  let c = -1;
  for (let i = 0; i < buf.length; i++) {
    c = (c >>> 8) ^ crcTable[(c ^ buf[i]) & 0xff];
  }
  return (c ^ -1) >>> 0;
}

function buildZipBuffer(rootDir: string): Buffer {
  const files = walkFiles(rootDir, rootDir);
  const localChunks: Buffer[] = [];
  const centralChunks: Buffer[] = [];
  let offset = 0;

  for (const f of files) {
    const fullPath = path.join(rootDir, f.path);
    const data = fs.readFileSync(fullPath);
    const compressed = zlib.deflateRawSync(data);
    const nameBuf = Buffer.from('ArtDroid/' + f.path, 'utf8');
    const crc = crc32(data);
    const isExec = f.path === 'gradlew';
    const extAttr = isExec ? (0o100755 << 16) : (0o100644 << 16);

    const localHeader = Buffer.alloc(30);
    localHeader.writeUInt32LE(0x04034b50, 0);
    localHeader.writeUInt16LE(20, 4);
    localHeader.writeUInt16LE(0x0800, 6);
    localHeader.writeUInt16LE(8, 8);
    localHeader.writeUInt16LE(0, 10);
    localHeader.writeUInt16LE(0, 12);
    localHeader.writeUInt32LE(crc, 14);
    localHeader.writeUInt32LE(compressed.length, 18);
    localHeader.writeUInt32LE(data.length, 22);
    localHeader.writeUInt16LE(nameBuf.length, 26);
    localHeader.writeUInt16LE(0, 28);

    localChunks.push(localHeader, nameBuf, compressed);

    const centralHeader = Buffer.alloc(46);
    centralHeader.writeUInt32LE(0x02014b50, 0);
    centralHeader.writeUInt16LE(0x031e, 4);
    centralHeader.writeUInt16LE(20, 6);
    centralHeader.writeUInt16LE(0x0800, 8);
    centralHeader.writeUInt16LE(8, 10);
    centralHeader.writeUInt16LE(0, 12);
    centralHeader.writeUInt16LE(0, 14);
    centralHeader.writeUInt32LE(crc, 16);
    centralHeader.writeUInt32LE(compressed.length, 20);
    centralHeader.writeUInt32LE(data.length, 24);
    centralHeader.writeUInt16LE(nameBuf.length, 28);
    centralHeader.writeUInt16LE(0, 30);
    centralHeader.writeUInt16LE(0, 32);
    centralHeader.writeUInt16LE(0, 34);
    centralHeader.writeUInt16LE(0, 36);
    centralHeader.writeUInt32LE(extAttr >>> 0, 38);
    centralHeader.writeUInt32LE(offset, 42);

    centralChunks.push(centralHeader, nameBuf);
    offset += localHeader.length + nameBuf.length + compressed.length;
  }

  const centralSize = centralChunks.reduce((acc, b) => acc + b.length, 0);
  const endRecord = Buffer.alloc(22);
  endRecord.writeUInt32LE(0x06054b50, 0);
  endRecord.writeUInt16LE(0, 4);
  endRecord.writeUInt16LE(0, 6);
  endRecord.writeUInt16LE(files.length, 8);
  endRecord.writeUInt16LE(files.length, 10);
  endRecord.writeUInt32LE(centralSize, 12);
  endRecord.writeUInt32LE(offset, 16);
  endRecord.writeUInt16LE(0, 20);

  return Buffer.concat([...localChunks, ...centralChunks, endRecord]);
}

app.get('/api/tree', (_req, res) => {
  const files = walkFiles(ARTDROID_DIR, ARTDROID_DIR);
  res.json({
    root: 'ArtDroid',
    packageName: 'com.alfadesk.artdroid',
    minSdk: 21,
    compileSdk: 35,
    version: '1.0.0',
    fileCount: files.length,
    files,
  });
});

app.get('/api/file', (req, res) => {
  const relPath = typeof req.query.path === 'string' ? req.query.path : '';
  if (!relPath || relPath.includes('..')) {
    res.status(400).json({ error: 'Invalid path' });
    return;
  }
  const target = path.resolve(ARTDROID_DIR, relPath);
  if (!target.startsWith(ARTDROID_DIR) || !fs.existsSync(target) || fs.statSync(target).isDirectory()) {
    res.status(404).json({ error: 'File not found' });
    return;
  }
  const ext = path.extname(target).toLowerCase();
  if (ext === '.png' || ext === '.jar') {
    res.json({
      path: relPath,
      binary: true,
      size: fs.statSync(target).size,
      content: `Binary file (${ext}) — ${fs.statSync(target).size} bytes`,
    });
    return;
  }
  const content = fs.readFileSync(target, 'utf8');
  res.json({ path: relPath, binary: false, size: content.length, content });
});

app.get('/api/download-zip', (_req, res) => {
  const zipBuffer = buildZipBuffer(ARTDROID_DIR);
  res.setHeader('Content-Type', 'application/zip');
  res.setHeader('Content-Disposition', 'attachment; filename="ArtDroid-v1.0.0.zip"');
  res.send(zipBuffer);
});

async function start() {
  if (process.env.NODE_ENV === 'production') {
    const distPath = path.resolve(process.cwd(), 'dist');
    app.use(express.static(distPath));
    app.get('*', (_req, res) => {
      res.sendFile(path.join(distPath, 'index.html'));
    });
  } else {
    const vite = await createViteServer({
      server: { middlewareMode: true },
      appType: 'spa',
    });
    app.use(vite.middlewares);
  }

  app.listen(PORT, '0.0.0.0', () => {
    console.log(`ArtDroid Repository Console listening on http://localhost:${PORT}`);
  });
}

start();
