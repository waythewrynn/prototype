export interface SideBySideRow {
  leftNum: number | null;
  rightNum: number | null;
  leftText: string;
  rightText: string;
  type: 'equal' | 'added' | 'removed' | 'modified';
  leftTokens?: { text: string; changed: boolean }[];
  rightTokens?: { text: string; changed: boolean }[];
}

function diffWords(a: string, b: string): {
  left: { text: string; changed: boolean }[];
  right: { text: string; changed: boolean }[];
} {
  const ta = a.split(/(\s+)/);
  const tb = b.split(/(\s+)/);
  const m = ta.length;
  const n = tb.length;
  const dp: number[][] = Array.from({ length: m + 1 }, () => Array(n + 1).fill(0));
  for (let i = m - 1; i >= 0; i--) {
    for (let j = n - 1; j >= 0; j--) {
      dp[i][j] = ta[i] === tb[j] ? 1 + dp[i + 1][j + 1] : Math.max(dp[i + 1][j], dp[i][j + 1]);
    }
  }
  const left: { text: string; changed: boolean }[] = [];
  const right: { text: string; changed: boolean }[] = [];
  let i = 0;
  let j = 0;
  while (i < m && j < n) {
    if (ta[i] === tb[j]) {
      left.push({ text: ta[i], changed: false });
      right.push({ text: tb[j], changed: false });
      i++;
      j++;
    } else if (dp[i + 1][j] >= dp[i][j + 1]) {
      left.push({ text: ta[i], changed: true });
      i++;
    } else {
      right.push({ text: tb[j], changed: true });
      j++;
    }
  }
  while (i < m) left.push({ text: ta[i++], changed: true });
  while (j < n) right.push({ text: tb[j++], changed: true });
  return { left, right };
}

export function computeSideBySideDiff(leftRaw: string, rightRaw: string): SideBySideRow[] {
  const a = leftRaw ? leftRaw.replace(/\r\n/g, '\n').split('\n') : [];
  const b = rightRaw ? rightRaw.replace(/\r\n/g, '\n').split('\n') : [];
  const m = a.length;
  const n = b.length;

  const dp: number[][] = Array.from({ length: m + 1 }, () => Array(n + 1).fill(0));
  for (let i = m - 1; i >= 0; i--) {
    for (let j = n - 1; j >= 0; j--) {
      dp[i][j] = a[i] === b[j] ? 1 + dp[i + 1][j + 1] : Math.max(dp[i + 1][j], dp[i][j + 1]);
    }
  }

  type Op = { kind: 'eq' | 'del' | 'add'; line: string; num: number };
  const ops: Op[] = [];
  let i = 0;
  let j = 0;
  while (i < m && j < n) {
    if (a[i] === b[j]) {
      ops.push({ kind: 'eq', line: a[i], num: i + 1 });
      i++;
      j++;
    } else if (dp[i + 1][j] >= dp[i][j + 1]) {
      ops.push({ kind: 'del', line: a[i], num: i + 1 });
      i++;
    } else {
      ops.push({ kind: 'add', line: b[j], num: j + 1 });
      j++;
    }
  }
  while (i < m) {
    ops.push({ kind: 'del', line: a[i], num: i + 1 });
    i++;
  }
  while (j < n) {
    ops.push({ kind: 'add', line: b[j], num: j + 1 });
    j++;
  }

  // Pair consecutive del + add blocks into aligned IntelliJ-style rows
  const rows: SideBySideRow[] = [];
  let rNum = 0;
  let k = 0;
  while (k < ops.length) {
    if (ops[k].kind === 'eq') {
      rNum++;
      rows.push({
        leftNum: ops[k].num,
        rightNum: rNum,
        leftText: ops[k].line,
        rightText: ops[k].line,
        type: 'equal',
      });
      k++;
      continue;
    }

    const dels: Op[] = [];
    const adds: Op[] = [];
    while (k < ops.length && ops[k].kind !== 'eq') {
      if (ops[k].kind === 'del') dels.push(ops[k]);
      else adds.push(ops[k]);
      k++;
    }

    const maxLen = Math.max(dels.length, adds.length);
    for (let x = 0; x < maxLen; x++) {
      const d = dels[x];
      const ad = adds[x];
      if (d && ad) {
        rNum++;
        const wd = diffWords(d.line, ad.line);
        rows.push({
          leftNum: d.num,
          rightNum: rNum,
          leftText: d.line,
          rightText: ad.line,
          type: 'modified',
          leftTokens: wd.left,
          rightTokens: wd.right,
        });
      } else if (d) {
        rows.push({
          leftNum: d.num,
          rightNum: null,
          leftText: d.line,
          rightText: '',
          type: 'removed',
        });
      } else if (ad) {
        rNum++;
        rows.push({
          leftNum: null,
          rightNum: rNum,
          leftText: '',
          rightText: ad.line,
          type: 'added',
        });
      }
    }
  }

  return rows;
}
