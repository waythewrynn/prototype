import fs from 'node:fs';
import path from 'node:path';
import zlib from 'node:zlib';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const outPng = path.resolve(__dirname, '../app-icon.png');

// Generate a clean 256x256 RGBA PNG (deep navy rounded square with gold Spec Studio emblem)
const W = 256;
const H = 256;
const raw = Buffer.alloc((W * 4 + 1) * H);

for (let y = 0; y < H; y++) {
  const rowStart = y * (W * 4 + 1);
  raw[rowStart] = 0; // filter type 0
  for (let x = 0; x < W; x++) {
    const px = rowStart + 1 + x * 4;
    // Rounded corners mask
    const r = 44;
    let inside = true;
    const cx = x < r ? r : x >= W - r ? W - r - 1 : x;
    const cy = y < r ? r : y >= H - r ? H - r - 1 : y;
    const dx = x - cx;
    const dy = y - cy;
    if (dx * dx + dy * dy > r * r) inside = false;

    if (!inside) {
      raw[px] = 0; raw[px + 1] = 0; raw[px + 2] = 0; raw[px + 3] = 0;
      continue;
    }

    // Background navy gradient (#071226 -> #0b2d6b)
    const t = y / H;
    let R = Math.round(7 + 14 * t);
    let G = Math.round(18 + 38 * t);
    let B = Math.round(38 + 80 * t);

    // Subtle blue border ring
    const edgeDist = Math.min(x, y, W - 1 - x, H - 1 - y);
    if (edgeDist < 8) {
      R = 59; G = 130; B = 246;
    }

    // Gold geometric "Spec" document bars in center
    const inCard = x >= 56 && x <= 200 && y >= 54 && y <= 202;
    if (inCard) {
      const bar1 = y >= 72 && y <= 94 && x >= 74 && x <= 182;
      const bar2 = y >= 112 && y <= 130 && x >= 74 && x <= 162;
      const bar3 = y >= 146 && y <= 164 && x >= 74 && x <= 140;
      const dot = (x - 170) ** 2 + (y - 166) ** 2 <= 18 ** 2;
      if (bar1 || dot) {
        R = 250; G = 204; B = 21; // Gold accent
      } else if (bar2 || bar3) {
        R = 147; G = 197; B = 253; // Light blue
      }
    }

    raw[px] = R; raw[px + 1] = G; raw[px + 2] = B; raw[px + 3] = 255;
  }
}

function crc32(buf) {
  let c = 0xffffffff;
  for (let i = 0; i < buf.length; i++) {
    c ^= buf[i];
    for (let k = 0; k < 8; k++) c = (c >>> 1) ^ (0xedb88320 & -(c & 1));
  }
  return (c ^ 0xffffffff) >>> 0;
}

function chunk(type, data) {
  const len = Buffer.alloc(4);
  len.writeUInt32BE(data.length, 0);
  const t = Buffer.from(type, 'ascii');
  const crc = Buffer.alloc(4);
  crc.writeUInt32BE(crc32(Buffer.concat([t, data])), 0);
  return Buffer.concat([len, t, data, crc]);
}

const ihdr = Buffer.alloc(13);
ihdr.writeUInt32BE(W, 0);
ihdr.writeUInt32BE(H, 4);
ihdr[8] = 8; // bit depth
ihdr[9] = 6; // RGBA
ihdr[10] = 0; ihdr[11] = 0; ihdr[12] = 0;

const png = Buffer.concat([
  Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]),
  chunk('IHDR', ihdr),
  chunk('IDAT', zlib.deflateSync(raw)),
  chunk('IEND', Buffer.alloc(0)),
]);

fs.writeFileSync(outPng, png);
console.log('Generated', outPng);
