# Plants vs Zombies: Arena Shooter 🌻🧟

Шутер про горохострела против волн зомби. Две версии в одном репозитории:

| Версия | Файл | Как запустить |
|---|---|---|
| 🌐 **3D FPS (веб)** | `index.html` + `game.js` | Открыть через локальный сервер (см. ниже) или GitHub Pages |
| 🖥️ **Десктоп (.exe)** | `game.py` | Скачать готовый `.exe` из Releases (ниже) или собрать самому |

## ⬇️ Скачать .exe (Windows, без Python)

**https://github.com/dimasik1325/Plants-VS-Zombies/releases/download/exe-latest/PlantsVsZombies.exe**

Скачай файл и просто запусти — всё уже внутри (игра + картинки).

## 🎮 Управление

**Веб-версия (3D от первого лица):**
- WASD — движение, мышь — обзор, ЛКМ — стрелять
- R — перезарядка, Shift — спринт, Space — прыжок
- На телефоне: джойстик слева, свайп справа — обзор, кнопки огня/прыжка

**Десктоп-версия (вид сверху):**
- WASD — движение, мышь — прицел, ЛКМ — стрелять
- R — перезарядка, Shift — спринт, P — пауза, Esc — меню

## 🧩 Что внутри

- **3D-модели (glTF/GLB — тот же формат, что на Sketchfab):**
  - `models/zombie.glb` — Soldier (зомби, анимация ходьбы)
  - `models/zombie2.glb` — Xbot (быстрый зомби)
  - `models/robot.glb` — RobotExpressive (босс каждую 5-ю волну)
  - `models/flower.glb` — цветок (декор арены)
  - > ⚠️ Прямая загрузка с Sketchfab требует аккаунт/API-ключ, поэтому взяты
  > > эквивалентные свободные GLB-модели с GitHub (Three.js examples, лицензия MIT).
  > > Любую свою модель со Sketchfab можно положить в `models/` — игра подхватит её
  > > (замени файл `zombie.glb` / `zombie2.glb` / `robot.glb`).
- **Сгенерированные ИИ-картинки:** `assets/textures/sky.jpg` (небо), `ground.jpg` (земля),
  `logo.jpg` (арт для меню), `assets/sprites/player.png` (горохострел), `zombie.png` (зомби)
- **Движок:** Three.js r160 (веб) и pygame-ce (десктоп), звуки синтезируются кодом — файлов не нужно

## ▶️ Запуск веб-версии локально

```bash
python3 -m http.server 8000
# открыть http://localhost:8000
```

## 🔨 Сборка .exe вручную

```bash
pip install pygame-ce pyinstaller
pyinstaller --onefile --windowed --name PlantsVsZombies --add-data "assets;assets" game.py
# готовый файл: dist/PlantsVsZombies.exe
```

При каждом push в ветку `arena/**` GitHub Actions автоматически собирает свежий `.exe`
и публикует его в релиз `exe-latest` (см. `.github/workflows/build-exe.yml`).
