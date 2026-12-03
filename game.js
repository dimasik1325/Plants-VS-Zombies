// Plants vs Zombies: Arena Shooter — 3D FPS (Three.js + glTF models + AI-generated textures)
import * as THREE from 'three';
import { PointerLockControls } from './vendor/controls/PointerLockControls.js';
import { GLTFLoader } from './vendor/loaders/GLTFLoader.js';

const $ = id => document.getElementById(id);
const isTouch = 'ontouchstart' in window;

// ---------------- Audio (procedural, no files needed) ----------------
let AC = null;
function audio() { if (!AC) AC = new (window.AudioContext || window.webkitAudioContext)(); if (AC.state === 'suspended') AC.resume(); return AC; }
function beep(freq, dur, type = 'square', vol = 0.15, slide = 0) {
  try {
    const ac = audio(), o = ac.createOscillator(), g = ac.createGain();
    o.type = type; o.frequency.value = freq;
    if (slide) o.frequency.exponentialRampToValueAtTime(Math.max(30, freq + slide), ac.currentTime + dur);
    g.gain.setValueAtTime(vol, ac.currentTime);
    g.gain.exponentialRampToValueAtTime(0.001, ac.currentTime + dur);
    o.connect(g).connect(ac.destination); o.start(); o.stop(ac.currentTime + dur);
  } catch (e) {}
}
const sfx = {
  shoot: () => { beep(700, 0.08, 'square', 0.08, -500); beep(150, 0.06, 'sawtooth', 0.05, -80); },
  hit: () => beep(200, 0.07, 'triangle', 0.12, -100),
  kill: () => beep(400, 0.35, 'sawtooth', 0.12, -350),
  hurt: () => beep(110, 0.25, 'sawtooth', 0.2, -60),
  pickup: () => { beep(660, 0.1, 'sine', 0.15); setTimeout(() => beep(990, 0.15, 'sine', 0.15), 90); },
  reload: () => { beep(300, 0.07, 'square', 0.1); setTimeout(() => beep(500, 0.07, 'square', 0.1), 150); },
  wave: () => { beep(220, 0.2, 'sawtooth', 0.15); setTimeout(() => beep(330, 0.3, 'sawtooth', 0.15), 180); },
  empty: () => beep(900, 0.05, 'square', 0.08),
};

// ---------------- Renderer / Scene ----------------
const container = $('game-container');
const renderer = new THREE.WebGLRenderer({ antialias: true });
renderer.setSize(innerWidth, innerHeight);
renderer.setPixelRatio(Math.min(devicePixelRatio, 2));
renderer.shadowMap.enabled = true;
renderer.shadowMap.type = THREE.PCFSoftShadowMap;
container.appendChild(renderer.domElement);

const scene = new THREE.Scene();
scene.fog = new THREE.Fog(0xff9a5c, 40, 140);
const camera = new THREE.PerspectiveCamera(75, innerWidth / innerHeight, 0.1, 500);
camera.position.set(0, 1.7, 18);

const hemi = new THREE.HemisphereLight(0xffe0b2, 0x3a5f2a, 0.9);
scene.add(hemi);
const sun = new THREE.DirectionalLight(0xffd9a0, 1.6);
sun.position.set(30, 45, 20);
sun.castShadow = true;
sun.shadow.mapSize.set(2048, 2048);
sun.shadow.camera.left = -60; sun.shadow.camera.right = 60;
sun.shadow.camera.top = 60; sun.shadow.camera.bottom = -60;
scene.add(sun);

// ---------------- Textures (AI-generated) ----------------
const texLoader = new THREE.TextureLoader();
function loadTex(path, rx = 1, ry = 1) {
  const t = texLoader.load(path);
  t.wrapS = t.wrapT = THREE.RepeatWrapping;
  t.repeat.set(rx, ry);
  t.colorSpace = THREE.SRGBColorSpace;
  return t;
}
const skyTex = loadTex('assets/textures/sky.jpg');
skyTex.wrapS = skyTex.wrapT = THREE.ClampToEdgeWrapping;
const skySphere = new THREE.Mesh(
  new THREE.SphereGeometry(220, 24, 16),
  new THREE.MeshBasicMaterial({ map: skyTex, side: THREE.BackSide, fog: false })
);
scene.add(skySphere);

const ground = new THREE.Mesh(
  new THREE.PlaneGeometry(130, 130),
  new THREE.MeshStandardMaterial({ map: loadTex('assets/textures/ground.jpg', 16, 16), roughness: 1 })
);
ground.rotation.x = -Math.PI / 2;
ground.receiveShadow = true;
scene.add(ground);

// ---------------- Arena props + colliders ----------------
const ARENA = 58; // half-size
const colliders = []; // {x, z, r}
function addCollider(x, z, r) { colliders.push({ x, z, r }); }

const woodMat = new THREE.MeshStandardMaterial({ color: 0x8d6e63, roughness: 0.9 });
const leafMat = new THREE.MeshStandardMaterial({ color: 0x43a047, roughness: 0.8 });
const trunkMat = new THREE.MeshStandardMaterial({ color: 0x6d4c41, roughness: 1 });

// Fence walls
const wallGeo = new THREE.BoxGeometry(ARENA * 2 + 4, 4, 1);
[[0, -ARENA, 0], [0, ARENA, 0], [-ARENA, 0, Math.PI / 2], [ARENA, 0, Math.PI / 2]].forEach(([x, z, ry]) => {
  const w = new THREE.Mesh(wallGeo, woodMat);
  w.position.set(x, 2, z); w.rotation.y = ry; w.castShadow = w.receiveShadow = true;
  scene.add(w);
});
// Fence posts
for (let i = -ARENA; i <= ARENA; i += 8) {
  [[i, -ARENA], [i, ARENA], [-ARENA, i], [ARENA, i]].forEach(([x, z]) => {
    const p = new THREE.Mesh(new THREE.BoxGeometry(0.7, 5, 0.7), trunkMat);
    p.position.set(x, 2.5, z); p.castShadow = true; scene.add(p);
  });
}
// Crates
const crateMat = new THREE.MeshStandardMaterial({ color: 0xc9a227, roughness: 0.7 });
[[-20, -15], [22, -20], [-25, 20], [18, 25], [0, -35], [-38, 0], [38, 5], [10, 38]].forEach(([x, z]) => {
  const c = new THREE.Mesh(new THREE.BoxGeometry(3, 3, 3), crateMat);
  c.position.set(x, 1.5, z); c.rotation.y = Math.random() * 0.8; c.castShadow = c.receiveShadow = true;
  scene.add(c); addCollider(x, z, 2.4);
});
// Trees
[[-40, -40], [42, -38], [-42, 38], [40, 40], [-10, -45], [30, 45]].forEach(([x, z]) => {
  const g = new THREE.Group();
  const trunk = new THREE.Mesh(new THREE.CylinderGeometry(0.5, 0.8, 4, 8), trunkMat);
  trunk.position.y = 2; trunk.castShadow = true; g.add(trunk);
  const top = new THREE.Mesh(new THREE.SphereGeometry(2.6, 10, 8), leafMat);
  top.position.y = 5.4; top.castShadow = true; g.add(top);
  g.position.set(x, 0, z); scene.add(g); addCollider(x, z, 1.4);
});

// ---------------- Player gun (pea shooter viewmodel) ----------------
const gun = new THREE.Group();
const gunBody = new THREE.Mesh(new THREE.CylinderGeometry(0.09, 0.11, 0.7, 10), new THREE.MeshStandardMaterial({ color: 0x2e7d32 }));
gunBody.rotation.x = Math.PI / 2; gun.add(gunBody);
const gunHead = new THREE.Mesh(new THREE.SphereGeometry(0.16, 12, 10), new THREE.MeshStandardMaterial({ color: 0x66bb6a }));
gunHead.position.z = -0.4; gun.add(gunHead);
const gunLeaf = new THREE.Mesh(new THREE.BoxGeometry(0.3, 0.03, 0.18), leafMat);
gunLeaf.position.set(0, 0.12, 0.1); gunLeaf.rotation.z = 0.4; gun.add(gunLeaf);
gun.position.set(0.28, -0.24, -0.55);
camera.add(gun);
scene.add(camera);
let recoil = 0;

// ---------------- Models (glTF — same format as Sketchfab downloads) ----------------
const loader = new GLTFLoader();
const modelCache = {}; // type -> {scene, anims}
let loadedCount = 0;
const MODEL_FILES = { zombie: 'models/zombie.glb', zombie2: 'models/zombie2.glb', robot: 'models/robot.glb', flower: 'models/flower.glb' };

function pickAnim(anims, keywords) {
  for (const k of keywords) {
    const a = anims.find(a => a.name.toLowerCase().includes(k));
    if (a) return a;
  }
  return anims[0] || null;
}

function loadModels() {
  const total = Object.keys(MODEL_FILES).length;
  Object.entries(MODEL_FILES).forEach(([type, path]) => {
    loader.load(path, gltf => {
      modelCache[type] = { scene: gltf.scene, anims: gltf.animations };
      loadedCount++;
      $('load-progress').textContent = Math.round(loadedCount / total * 100) + '%';
      if (loadedCount === total) { $('loading').textContent = '✅ Модели загружены!'; $('play-btn').disabled = false; }
    }, undefined, err => {
      console.warn('Model failed:', path, err);
      loadedCount++;
      $('load-progress').textContent = Math.round(loadedCount / total * 100) + '%';
      if (loadedCount === total) { $('loading').textContent = '⚠️ Часть моделей не загрузилась — будут использованы запасные.'; $('play-btn').disabled = false; }
    });
  });
}
loadModels();

// Decorative flowers (from flower.glb) once loaded
setInterval(() => {
  if (modelCache.flower && !modelCache.flower._decorated) {
    modelCache.flower._decorated = true;
    for (let i = 0; i < 14; i++) {
      const f = modelCache.flower.scene.clone();
      f.position.set((Math.random() - 0.5) * 100, 0, (Math.random() - 0.5) * 100);
      f.scale.setScalar(6 + Math.random() * 5);
      scene.add(f);
    }
  }
}, 500);

// ---------------- Game state ----------------
const S = {
  playing: false, health: 100, score: 0, kills: 0, wave: 0,
  ammo: 30, reloading: false, fireCd: 0, rapidUntil: 0,
  enemies: [], peas: [], pickups: [], spawnQueue: [], spawnTimer: 0,
};
const MAX_AMMO = 30, ARENA_LIMIT = ARENA - 2;

function showMessage(txt, ms = 2200) {
  const m = $('message'); m.textContent = txt; m.style.opacity = 1;
  clearTimeout(m._t); m._t = setTimeout(() => m.style.opacity = 0, ms);
}

// ---------------- Enemies ----------------
const ENEMY_TYPES = {
  zombie:  { hp: 60,  speed: 3.2, dmg: 10, score: 100, scale: 1.0,  anim: ['walk', 'run', 'idle'] },
  zombie2: { hp: 40,  speed: 5.2, dmg: 8,  score: 150, scale: 1.0,  anim: ['walk', 'run', 'idle'] },
  robot:   { hp: 500, speed: 2.4, dmg: 25, score: 1000, scale: 1.6, anim: ['walk', 'run', 'idle', 'dance'] },
};

function makeFallbackZombie(type) {
  const g = new THREE.Group();
  const body = new THREE.Mesh(new THREE.CapsuleGeometry(0.45, 0.9, 4, 8), new THREE.MeshStandardMaterial({ color: type === 'robot' ? 0x90a4ae : 0x7cb342 }));
  body.position.y = 1.1; body.castShadow = true; g.add(body);
  const head = new THREE.Mesh(new THREE.SphereGeometry(0.32, 10, 8), new THREE.MeshStandardMaterial({ color: type === 'robot' ? 0xb0bec5 : 0xaed581 }));
  head.position.y = 2.0; head.castShadow = true; g.add(head);
  return g;
}

function spawnEnemy(type) {
  const cfg = ENEMY_TYPES[type];
  let obj, mixer = null, walkClip = null;
  if (modelCache[type]) {
    obj = modelCache[type].scene.clone(true);
    obj.traverse(o => { if (o.isMesh) { o.castShadow = true; } });
    mixer = new THREE.AnimationMixer(obj);
    walkClip = pickAnim(modelCache[type].anims, cfg.anim);
    if (walkClip) mixer.clipAction(walkClip).play();
  } else {
    obj = makeFallbackZombie(type);
  }
  obj.scale.setScalar(cfg.scale);
  // spawn at random edge point away from player
  let x, z, tries = 0;
  do {
    const side = Math.floor(Math.random() * 4);
    x = (Math.random() - 0.5) * ARENA * 1.8;
    z = (Math.random() - 0.5) * ARENA * 1.8;
    if (side === 0) z = -ARENA + 3; if (side === 1) z = ARENA - 3;
    if (side === 2) x = -ARENA + 3; if (side === 3) x = ARENA - 3;
    tries++;
  } while (Math.hypot(x - camera.position.x, z - camera.position.z) < 18 && tries < 20);

  obj.position.set(x, 0, z);
  scene.add(obj);

  // HP bar (sprites)
  const bg = new THREE.Sprite(new THREE.SpriteMaterial({ color: 0xaa0000, depthTest: false }));
  bg.scale.set(1.2, 0.16, 1); bg.position.y = 2.5 * cfg.scale;
  const fg = new THREE.Sprite(new THREE.SpriteMaterial({ color: 0x39ff14, depthTest: false }));
  fg.scale.set(1.16, 0.12, 1); fg.position.y = 2.5 * cfg.scale;
  obj.add(bg); obj.add(fg);

  const e = { obj, mixer, type, cfg, hp: cfg.hp * (1 + (S.wave - 1) * 0.12), maxHp: cfg.hp * (1 + (S.wave - 1) * 0.12), atkCd: 0, dead: false, deadT: 0, flash: 0, bg, fg, wobble: Math.random() * 10 };
  S.enemies.push(e);
  return e;
}

function damageEnemy(e, dmg) {
  if (e.dead) return;
  e.hp -= dmg; e.flash = 0.12;
  e.obj.traverse(o => { if (o.isMesh && o.material && o.material.emissive) o.material.emissive.setHex(0x661111); });
  sfx.hit();
  const hm = $('hitmarker'); hm.style.opacity = 1; setTimeout(() => hm.style.opacity = 0, 120);
  if (e.hp <= 0) killEnemy(e);
}

function killEnemy(e) {
  e.dead = true; e.deadT = 0;
  S.kills++; S.score += e.cfg.score;
  sfx.kill();
  if (Math.random() < 0.18) spawnPickup(e.obj.position);
}

function updateEnemies(dt) {
  const pp = camera.position;
  for (let i = S.enemies.length - 1; i >= 0; i--) {
    const e = S.enemies[i];
    if (e.dead) {
      e.deadT += dt;
      e.obj.rotation.x = Math.max(-Math.PI / 2, e.obj.rotation.x - dt * 4);
      e.obj.position.y = -Math.max(0, (e.deadT - 1.2) * 1.2);
      e.bg.visible = e.fg.visible = false;
      if (e.deadT > 2.6) { scene.remove(e.obj); S.enemies.splice(i, 1); }
      continue;
    }
    if (e.flash > 0) {
      e.flash -= dt;
      if (e.flash <= 0) e.obj.traverse(o => { if (o.isMesh && o.material && o.material.emissive) o.material.emissive.setHex(0x000000); });
    }
    const dx = pp.x - e.obj.position.x, dz = pp.z - e.obj.position.z;
    const dist = Math.hypot(dx, dz);
    e.obj.rotation.y = Math.atan2(dx, dz);
    // separation from other enemies
    let sx = 0, sz = 0;
    for (const o of S.enemies) {
      if (o === e || o.dead) continue;
      const ox = e.obj.position.x - o.obj.position.x, oz = e.obj.position.z - o.obj.position.z;
      const od = Math.hypot(ox, oz);
      if (od > 0.01 && od < 1.6) { sx += ox / od; sz += oz / od; }
    }
    if (dist > 1.7) {
      const sp = e.cfg.speed * (1 + (S.wave - 1) * 0.03);
      e.obj.position.x += (dx / dist * sp + sx * 1.5) * dt;
      e.obj.position.z += (dz / dist * sp + sz * 1.5) * dt;
    }
    e.obj.position.x = THREE.MathUtils.clamp(e.obj.position.x, -ARENA_LIMIT, ARENA_LIMIT);
    e.obj.position.z = THREE.MathUtils.clamp(e.obj.position.z, -ARENA_LIMIT, ARENA_LIMIT);
    if (e.mixer) e.mixer.update(dt);
    else { e.wobble += dt * 8; e.obj.position.y = Math.abs(Math.sin(e.wobble)) * 0.12; }
    // HP bar
    const pct = Math.max(0, e.hp / e.maxHp);
    e.fg.scale.x = 1.16 * pct;
    e.fg.center.set(0, 0.5);
    // attack player
    e.atkCd -= dt;
    if (dist < 2.1 && e.atkCd <= 0) {
      e.atkCd = 1.0;
      hurtPlayer(e.cfg.dmg);
    }
  }
}

// ---------------- Pickups ----------------
function spawnPickup(pos) {
  const roll = Math.random();
  const kind = roll < 0.45 ? 'health' : roll < 0.8 ? 'ammo' : 'rapid';
  const color = kind === 'health' ? 0xff1744 : kind === 'ammo' ? 0xffd600 : 0xff9100;
  const m = new THREE.Mesh(new THREE.OctahedronGeometry(0.45), new THREE.MeshStandardMaterial({ color, emissive: color, emissiveIntensity: 0.5 }));
  m.position.set(pos.x, 1.2, pos.z);
  m.castShadow = true;
  scene.add(m);
  S.pickups.push({ m, kind, t: 0 });
}
function updatePickups(dt) {
  const pp = camera.position;
  for (let i = S.pickups.length - 1; i >= 0; i--) {
    const p = S.pickups[i];
    p.t += dt;
    p.m.rotation.y += dt * 3;
    p.m.position.y = 1.2 + Math.sin(p.t * 3) * 0.25;
    if (p.t > 20) { scene.remove(p.m); S.pickups.splice(i, 1); continue; }
    if (Math.hypot(pp.x - p.m.position.x, pp.z - p.m.position.z) < 1.6 && Math.abs(pp.y - p.m.position.y) < 2.5) {
      sfx.pickup();
      if (p.kind === 'health') { S.health = Math.min(100, S.health + 35); flashOverlay('heal-overlay'); showMessage('❤️ +35 HP'); }
      if (p.kind === 'ammo') { S.ammo = MAX_AMMO; showMessage('🔫 Патроны пополнены'); }
      if (p.kind === 'rapid') { S.rapidUntil = performance.now() + 10000; showMessage('⚡ Скорострельность x2!'); }
      scene.remove(p.m); S.pickups.splice(i, 1);
    }
  }
}
function flashOverlay(id) {
  const o = $(id); o.style.transition = 'none'; o.style.opacity = 1;
  requestAnimationFrame(() => { o.style.transition = 'opacity .6s'; o.style.opacity = 0; });
}

// ---------------- Shooting ----------------
const peaGeo = new THREE.SphereGeometry(0.11, 8, 8);
const peaMat = new THREE.MeshBasicMaterial({ color: 0x76ff03 });
const muzzle = new THREE.PointLight(0xaaff66, 0, 8);
scene.add(muzzle);

function shoot() {
  if (S.reloading) return;
  if (S.ammo <= 0) { sfx.empty(); startReload(); return; }
  S.ammo--;
  sfx.shoot();
  recoil = 1;
  const dir = new THREE.Vector3();
  camera.getWorldDirection(dir);
  const start = camera.position.clone().add(dir.clone().multiplyScalar(0.6)).add(new THREE.Vector3(0, -0.1, 0));
  const pea = new THREE.Mesh(peaGeo, peaMat);
  pea.position.copy(start);
  scene.add(pea);
  S.peas.push({ m: pea, v: dir.multiplyScalar(55), life: 2.5 });
  muzzle.position.copy(start); muzzle.intensity = 6;
  setTimeout(() => muzzle.intensity = 0, 50);
  updateAmmoHUD();
}

function startReload() {
  if (S.reloading || S.ammo === MAX_AMMO) return;
  S.reloading = true; sfx.reload();
  $('reload-hint').textContent = 'Перезарядка…';
  setTimeout(() => { S.ammo = MAX_AMMO; S.reloading = false; $('reload-hint').textContent = 'R — перезарядка'; updateAmmoHUD(); }, 1200);
}

function updatePeas(dt) {
  for (let i = S.peas.length - 1; i >= 0; i--) {
    const p = S.peas[i];
    p.life -= dt;
    p.m.position.addScaledVector(p.v, dt);
    let remove = p.life <= 0 || Math.abs(p.m.position.x) > ARENA + 2 || Math.abs(p.m.position.z) > ARENA + 2 || p.m.position.y < 0;
    if (!remove) {
      for (const e of S.enemies) {
        if (e.dead) continue;
        const ep = e.obj.position;
        const dx = p.m.position.x - ep.x, dy = p.m.position.y - (ep.y + 1.2 * e.cfg.scale), dz = p.m.position.z - ep.z;
        if (dx * dx + dy * dy + dz * dz < (0.9 * e.cfg.scale) ** 2) {
          damageEnemy(e, 25);
          remove = true; break;
        }
      }
    }
    if (remove) { scene.remove(p.m); S.peas.splice(i, 1); }
  }
}

// ---------------- Player ----------------
function hurtPlayer(dmg) {
  if (!S.playing) return;
  S.health -= dmg;
  sfx.hurt();
  flashOverlay('damage-overlay');
  if (S.health <= 0) { S.health = 0; gameOver(); }
  updateHealthHUD();
}
function updateHealthHUD() {
  $('health-bar').style.width = S.health + '%';
  $('health-text').textContent = Math.ceil(S.health);
  $('health-bar').style.background = S.health > 50 ? 'linear-gradient(90deg,#4CAF50,#7CFC00)' : S.health > 25 ? 'linear-gradient(90deg,#FF9800,#FFC107)' : 'linear-gradient(90deg,#F44336,#FF5252)';
}
function updateAmmoHUD() {
  $('ammo').innerHTML = S.ammo + ' <span>/ ∞</span>';
  $('ammo').classList.toggle('low', S.ammo <= 8);
}

// ---------------- Waves ----------------
function startWave(n) {
  S.wave = n;
  $('wave-num').textContent = n;
  const count = 4 + n * 2;
  S.spawnQueue = [];
  for (let i = 0; i < count; i++) {
    let type = 'zombie';
    const r = Math.random();
    if (n >= 2 && r < 0.3) type = 'zombie2';
    S.spawnQueue.push(type);
  }
  if (n % 5 === 0) S.spawnQueue.push('robot');
  S.spawnTimer = 0;
  showMessage(n % 5 === 0 ? `🤖 ВОЛНА ${n} — БОСС!` : `🌊 ВОЛНА ${n}`);
  sfx.wave();
}
function updateWaves(dt) {
  if (S.spawnQueue.length > 0) {
    S.spawnTimer -= dt;
    if (S.spawnTimer <= 0) {
      S.spawnTimer = 1.1;
      spawnEnemy(S.spawnQueue.pop());
    }
  } else if (S.enemies.length === 0 && S.playing) {
    S.score += 250;
    startWave(S.wave + 1);
  }
  $('enemies-left').textContent = S.enemies.filter(e => !e.dead).length + S.spawnQueue.length;
  $('score').textContent = S.score;
}

// ---------------- Controls ----------------
const controls = new PointerLockControls(camera, renderer.domElement);
const keys = {};
addEventListener('keydown', e => { keys[e.code] = true; if (e.code === 'KeyR') startReload(); });
addEventListener('keyup', e => keys[e.code] = false);
let mouseDown = false;
addEventListener('mousedown', e => { if (e.button === 0 && S.playing && (controls.isLocked || isTouch)) mouseDown = true; });
addEventListener('mouseup', () => mouseDown = false);
controls.addEventListener('unlock', () => { if (S.playing && !isTouch) { mouseDown = false; $('pause').classList.remove('hidden'); } });
controls.addEventListener('lock', () => $('pause').classList.add('hidden'));

// Touch controls
const touch = { moveX: 0, moveY: 0, lookId: null, lx: 0, ly: 0 };
if (isTouch) {
  const joy = $('joystick'), knob = $('joystick-knob');
  let joyId = null;
  joy.addEventListener('touchstart', e => { joyId = e.changedTouches[0].identifier; e.preventDefault(); }, { passive: false });
  addEventListener('touchmove', e => {
    for (const t of e.changedTouches) {
      if (t.identifier === joyId) {
        const r = joy.getBoundingClientRect();
        let dx = (t.clientX - (r.left + 60)) / 45, dy = (t.clientY - (r.top + 60)) / 45;
        dx = THREE.MathUtils.clamp(dx, -1, 1); dy = THREE.MathUtils.clamp(dy, -1, 1);
        touch.moveX = dx; touch.moveY = dy;
        knob.style.left = 35 + dx * 32 + 'px'; knob.style.top = 35 + dy * 32 + 'px';
      } else if (t.identifier === touch.lookId) {
        camera.rotation.y -= (t.clientX - touch.lx) * 0.005;
        camera.rotation.x = THREE.MathUtils.clamp(camera.rotation.x - (t.clientY - touch.ly) * 0.005, -1.4, 1.4);
        touch.lx = t.clientX; touch.ly = t.clientY;
      }
    }
  }, { passive: false });
  addEventListener('touchstart', e => {
    for (const t of e.changedTouches) {
      if (t.clientX > innerWidth * 0.4 && touch.lookId === null && !e.target.closest('button') && !e.target.closest('#joystick')) {
        touch.lookId = t.identifier; touch.lx = t.clientX; touch.ly = t.clientY;
      }
    }
  });
  addEventListener('touchend', e => {
    for (const t of e.changedTouches) {
      if (t.identifier === joyId) { joyId = null; touch.moveX = touch.moveY = 0; knob.style.left = '35px'; knob.style.top = '35px'; }
      if (t.identifier === touch.lookId) touch.lookId = null;
    }
  });
  $('btn-fire').addEventListener('touchstart', e => { mouseDown = true; e.preventDefault(); }, { passive: false });
  $('btn-fire').addEventListener('touchend', () => mouseDown = false);
  $('btn-jump').addEventListener('touchstart', e => { keys['Space'] = true; e.preventDefault(); }, { passive: false });
  $('btn-jump').addEventListener('touchend', () => keys['Space'] = false);
  $('btn-reload').addEventListener('touchstart', e => { startReload(); e.preventDefault(); }, { passive: false });
}

const velocity = new THREE.Vector3();
let vy = 0, onGround = true;
function updatePlayer(dt) {
  const sprint = keys['ShiftLeft'] || keys['ShiftRight'];
  const speed = sprint ? 11 : 6.5;
  const fwd = new THREE.Vector3(); camera.getWorldDirection(fwd); fwd.y = 0; fwd.normalize();
  const right = new THREE.Vector3().crossVectors(fwd, new THREE.Vector3(0, 1, 0)).negate();
  const move = new THREE.Vector3();
  if (keys['KeyW']) move.add(fwd);
  if (keys['KeyS']) move.sub(fwd);
  if (keys['KeyD']) move.add(right);
  if (keys['KeyA']) move.sub(right);
  move.addScaledVector(fwd, -touch.moveY).addScaledVector(right, touch.moveX);
  if (move.lengthSq() > 0) move.normalize().multiplyScalar(speed);
  velocity.lerp(move, 1 - Math.pow(0.0001, dt));
  camera.position.addScaledVector(velocity, dt);
  // gravity / jump
  if (keys['Space'] && onGround) { vy = 7; onGround = false; }
  vy -= 20 * dt;
  camera.position.y += vy * dt;
  if (camera.position.y <= 1.7) { camera.position.y = 1.7; vy = 0; onGround = true; }
  // arena bounds + colliders
  camera.position.x = THREE.MathUtils.clamp(camera.position.x, -ARENA_LIMIT, ARENA_LIMIT);
  camera.position.z = THREE.MathUtils.clamp(camera.position.z, -ARENA_LIMIT, ARENA_LIMIT);
  for (const c of colliders) {
    const dx = camera.position.x - c.x, dz = camera.position.z - c.z;
    const d = Math.hypot(dx, dz);
    if (d > 0.01 && d < c.r + 0.6) {
      camera.position.x = c.x + dx / d * (c.r + 0.6);
      camera.position.z = c.z + dz / d * (c.r + 0.6);
    }
  }
  // gun recoil + bob
  recoil = Math.max(0, recoil - dt * 6);
  gun.position.z = -0.55 + recoil * 0.12;
  gun.position.y = -0.24 + Math.sin(performance.now() * 0.008) * (velocity.length() > 0.5 ? 0.015 : 0.004);
  // firing
  S.fireCd -= dt;
  const rapid = performance.now() < S.rapidUntil;
  $('rapid-indicator').classList.toggle('hidden', !rapid);
  if (mouseDown && S.fireCd <= 0) {
    shoot();
    S.fireCd = rapid ? 0.07 : 0.16;
  }
}

// ---------------- Flow ----------------
function resetGame() {
  for (const e of S.enemies) scene.remove(e.obj);
  for (const p of S.peas) scene.remove(p.m);
  for (const p of S.pickups) scene.remove(p.m);
  S.enemies = []; S.peas = []; S.pickups = []; S.spawnQueue = [];
  S.health = 100; S.score = 0; S.kills = 0; S.ammo = MAX_AMMO; S.reloading = false; S.rapidUntil = 0;
  camera.position.set(0, 1.7, 18);
  camera.rotation.set(0, Math.PI, 0);
  velocity.set(0, 0, 0); vy = 0;
  updateHealthHUD(); updateAmmoHUD();
  startWave(1);
}
function startGame() {
  audio();
  $('menu').classList.add('hidden');
  $('gameover').classList.add('hidden');
  $('pause').classList.add('hidden');
  $('hud').classList.remove('hidden');
  if (isTouch) $('touch-controls').classList.remove('hidden');
  S.playing = true;
  resetGame();
  if (!isTouch) controls.lock();
}
function gameOver() {
  S.playing = false;
  mouseDown = false;
  if (controls.isLocked) controls.unlock();
  $('final-wave').textContent = S.wave;
  $('final-score').textContent = S.score;
  $('final-kills').textContent = S.kills;
  $('gameover').classList.remove('hidden');
  $('touch-controls').classList.add('hidden');
  beep(200, 1, 'sawtooth', 0.2, -150);
}
$('play-btn').addEventListener('click', startGame);
$('retry-btn').addEventListener('click', startGame);
$('resume-btn').addEventListener('click', () => { if (!isTouch) controls.lock(); });
$('restart-btn').addEventListener('click', startGame);
addEventListener('resize', () => {
  camera.aspect = innerWidth / innerHeight;
  camera.updateProjectionMatrix();
  renderer.setSize(innerWidth, innerHeight);
});

// ---------------- Main loop ----------------
const clock = new THREE.Clock();
function animate() {
  requestAnimationFrame(animate);
  const dt = Math.min(clock.getDelta(), 0.05);
  if (S.playing) {
    updatePlayer(dt);
    updateEnemies(dt);
    updatePeas(dt);
    updatePickups(dt);
    updateWaves(dt);
  } else {
    // menu camera orbit
    const t = performance.now() * 0.0001;
    camera.position.set(Math.sin(t) * 26, 6 + Math.sin(t * 2.3) * 2, Math.cos(t) * 26);
    camera.lookAt(0, 1.5, 0);
    for (const e of S.enemies) if (e.mixer) e.mixer.update(dt);
  }
  renderer.render(scene, camera);
}
animate();
