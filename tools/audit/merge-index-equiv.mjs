// 用法：node tools/audit/merge-index-equiv.mjs（退出码 0 = 旧新逻辑完全一致，1 = 有差异）

// decorateListNow 改造前后「选入口卡 / 借卡排除 / 收成员卡」三处的等价性对拍。
// 旧：每张卡 × 每个成员逐个 sameMember + claimed/toHide 线性查找。
// 新：成员按 (stId 优先, 否则 name) 摊成集合，claimed/toHide 用身份集合。
// 两者在同一随机页面上必须给出同一张入口卡、同一批被收的成员卡。

function sameMember(m, item) {
  if (!item) return false;
  const msid = (m.stId || "").trim();
  if (msid.length > 0) return msid === item.stId;
  const nm = (m.name || "").trim();
  return nm.length > 0 && nm === item.name;
}

function oldPick(data, groups) {
  const claimed = [];
  const hide = [];
  const picks = [];
  for (const g of groups) {
    if (!g.enabled) continue;
    let card = null;
    for (const it of data) {
      const n = it.name;
      if (n === g.label || n === g.bare) { card = it; break; }
    }
    if (!card) {
      for (const m of g.members) {
        const hit = data.find((it) => !claimed.some((c) => c === it) && sameMember(m, it));
        if (hit) { card = hit; break; }
      }
    }
    if (!card) {
      const donor = data.find((it) => {
        if (!it || !it.name) return false;
        if (it.name.startsWith("聚合")) return false;
        if (claimed.some((c) => c === it)) return false;
        if (groups.some((gg) => gg.enabled && gg.members.some((m) => sameMember(m, it)))) return false;
        return true;
      });
      if (donor) { card = { name: g.label, stId: "COPY", clone: true }; }
    }
    if (!card) { picks.push(null); continue; }
    claimed.push(card);
    picks.push(card);
    for (const it of data) {
      if (it === card) continue;
      const hit = g.members.some((m) => sameMember(m, it));
      if (hit && !hide.some((h) => h === it)) hide.push(it);
    }
  }
  return { picks, claimed, hide };
}

function newPick(data, groups) {
  const claimed = new Map();
  const hide = [];
  const hideSet = new Map();
  const picks = [];
  const anyIds = new Set(), anyNames = new Set();
  for (const gg of groups) {
    if (!gg.enabled) continue;
    for (const m of gg.members) {
      const id = (m.stId || "").trim();
      if (id.length > 0) anyIds.add(id); else { const n = (m.name || "").trim(); if (n) anyNames.add(n); }
    }
  }
  const isMember = (it, ids, names) => {
    if (!it) return false;
    if (it.stId && ids.has(it.stId)) return true;
    return !!(it.name && names.has(it.name));
  };
  for (const g of groups) {
    if (!g.enabled) continue;
    let card = null;
    for (const it of data) {
      const n = it.name;
      if (n === g.label || n === g.bare) { card = it; break; }
    }
    if (!card) {
      for (const m of g.members) {
        const hit = data.find((it) => !claimed.has(it) && sameMember(m, it));
        if (hit) { card = hit; break; }
      }
    }
    if (!card) {
      const donor = data.find((it) => {
        if (!it || !it.name) return false;
        if (it.name.startsWith("聚合")) return false;
        if (claimed.has(it)) return false;
        if (isMember(it, anyIds, anyNames)) return false;
        return true;
      });
      if (donor) { card = { name: g.label, stId: "COPY", clone: true }; }
    }
    if (!card) { picks.push(null); continue; }
    claimed.set(card, true);
    picks.push(card);
    const hideIds = new Set(), hideNames = new Set();
    for (const m of g.members) {
      const id = (m.stId || "").trim();
      if (id.length > 0) hideIds.add(id); else { const n = (m.name || "").trim(); if (n) hideNames.add(n); }
    }
    for (const it of data) {
      if (it === card) continue;
      if (isMember(it, hideIds, hideNames) && !hideSet.has(it)) { hideSet.set(it, true); hide.push(it); }
    }
  }
  return { picks, claimed: [...claimed.keys()], hide };
}

let seed = 20261202;
function rnd() { seed = (seed * 1103515245 + 12345) & 0x7fffffff; return seed / 0x7fffffff; }
function pickOne(arr) { return arr[Math.floor(rnd() * arr.length)]; }
const NAMES = ["A", "B", "C", "D", "E", "F", "G", "H", "聚合 · X（3 条）", "聚合 · X"];
const IDS = ["", "s1", "s2", "s3", "s4"];

function makeCase() {
  const n = 6 + Math.floor(rnd() * 18);
  const data = [];
  for (let i = 0; i < n; i++) data.push({ name: pickOne(NAMES) + i, stId: pickOne(IDS) });
  const groups = [];
  const gn = 1 + Math.floor(rnd() * 4);
  for (let gi = 0; gi < gn; gi++) {
    const members = [];
    const mn = 1 + Math.floor(rnd() * 6);
    for (let mi = 0; mi < mn; mi++) members.push({ name: pickOne(NAMES), stId: pickOne(IDS) });
    const useExisting = rnd() < 0.5;
    const base = useExisting ? pickOne(data).name : "Z" + gi;
    groups.push({ enabled: rnd() < 0.8, label: base + (useExisting ? "" : "（2 条）"), bare: base, members });
  }
  return { data, groups };
}

let diffs = 0;
const N = 20000;
for (let i = 0; i < N; i++) {
  const c = makeCase();
  const a = oldPick(c.data, c.groups);
  const b = newPick(c.data, c.groups);
  // 克隆出来的入口卡两边各自新造对象，不能按身份比：统一换成「data 下标」或「CLONE:名字」
  const key = (o) => (o == null ? "-" : o.clone ? "CLONE:" + o.name : "IDX" + c.data.indexOf(o));
  const samePicks = a.picks.length === b.picks.length && a.picks.every((p, k) => key(p) === key(b.picks[k]));
  // claimed 只被用来做「这张卡归了别的组没有」的成员判断，重复记几次不影响结果 —— 按集合比
  const setA = new Set(a.claimed.map(key));
  const setB = new Set(b.claimed.map(key));
  const sameClaimed = setA.size === setB.size && [...setA].every((x) => setB.has(x));
  const sameHide = a.hide.length === b.hide.length && a.hide.every((h) => b.hide.some((x) => key(h) === key(x)));
  if (!(samePicks && sameClaimed && sameHide)) {
    diffs++;
    if (diffs <= 2) console.log("DIFF case " + i + " " + JSON.stringify(c));
  }
}

console.log("cases=" + N + " diffs=" + diffs);
process.exitCode = diffs === 0 ? 0 : 1;

