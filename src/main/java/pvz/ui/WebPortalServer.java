package pvz.ui;

import pvz.core.Constants;
import pvz.core.GameProfile;
import pvz.core.SoundEngine;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import javax.swing.SwingUtilities;
import java.awt.Graphics2D;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class WebPortalServer {
    private final int port;
    private final File releaseDir;
    private GamePanel panel;
    private volatile byte[] latestJpeg = new byte[0];

    public WebPortalServer(int port, File releaseDir) {
        this.port = port;
        this.releaseDir = releaseDir;
    }

    public void start() throws Exception {
        SoundEngine.setHeadlessMuted(true);
        SwingUtilities.invokeAndWait(() -> {
            GameProfile profile = new GameProfile();
            panel = new GamePanel(profile);
            panel.setSize(Constants.WIDTH, Constants.HEIGHT);
            panel.doLayout();
            panel.startLoop();
        });

        // Frame encoder thread (20 FPS crisp JPEG stream)
        Thread renderer = new Thread(this::renderLoop, "pvz-web-renderer");
        renderer.setDaemon(true);
        renderer.start();

        ExecutorService httpPool = Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r, "pvz-http-worker");
            t.setDaemon(true);
            return t;
        });

        try (ServerSocket server = new ServerSocket(port, 128, InetAddress.getByName("0.0.0.0"))) {
            System.out.println("PVZ Web Portal & Download Server listening on 0.0.0.0:" + port);
            while (!Thread.currentThread().isInterrupted()) {
                Socket client = server.accept();
                httpPool.submit(() -> handleClient(client));
            }
        }
    }

    private void renderLoop() {
        BufferedImage frame = new BufferedImage(Constants.WIDTH, Constants.HEIGHT, BufferedImage.TYPE_INT_RGB);
        while (!Thread.currentThread().isInterrupted()) {
            try {
                SwingUtilities.invokeAndWait(() -> {
                    Graphics2D g = frame.createGraphics();
                    panel.paint(g);
                    g.dispose();
                });
                ByteArrayOutputStream baos = new ByteArrayOutputStream(90000);
                Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpeg");
                if (writers.hasNext()) {
                    ImageWriter writer = writers.next();
                    ImageWriteParam param = writer.getDefaultWriteParam();
                    if (param.canWriteCompressed()) {
                        param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                        param.setCompressionQuality(0.84f);
                    }
                    try (MemoryCacheImageOutputStream ios = new MemoryCacheImageOutputStream(baos)) {
                        writer.setOutput(ios);
                        writer.write(null, new IIOImage(frame, null, null), param);
                    } finally {
                        writer.dispose();
                    }
                } else {
                    ImageIO.write(frame, "png", baos);
                }
                latestJpeg = baos.toByteArray();
                Thread.sleep(50);
            } catch (Throwable ignored) {
            }
        }
    }

    private void handleClient(Socket socket) {
        try (Socket s = socket;
             InputStream rawIn = s.getInputStream();
             OutputStream rawOut = new BufferedOutputStream(s.getOutputStream())) {
            s.setSoTimeout(15000);
            BufferedReader reader = new BufferedReader(new InputStreamReader(rawIn, StandardCharsets.UTF_8));
            String reqLine = reader.readLine();
            if (reqLine == null || reqLine.isEmpty()) return;

            String line;
            while ((line = reader.readLine()) != null && !line.isEmpty()) {
                // Consume HTTP headers (accept any Host/Origin)
            }

            String[] parts = reqLine.split("\\s+");
            if (parts.length < 2) return;
            String fullPath = parts[1];
            String path = fullPath;
            String query = "";
            int qIdx = fullPath.indexOf('?');
            if (qIdx >= 0) {
                path = fullPath.substring(0, qIdx);
                query = fullPath.substring(qIdx + 1);
            }

            if ("/".equals(path) || "/index.html".equals(path)) {
                byte[] html = buildPortalHtml().getBytes(StandardCharsets.UTF_8);
                writeResponse(rawOut, "200 OK", "text/html; charset=utf-8", html, null);
            } else if ("/frame.jpg".equals(path)) {
                byte[] img = latestJpeg;
                writeResponse(rawOut, "200 OK", "image/jpeg", img, null);
            } else if ("/input".equals(path)) {
                handleInputEvent(parseQuery(query));
                writeResponse(rawOut, "200 OK", "application/json", "{\"ok\":true}".getBytes(StandardCharsets.UTF_8), null);
            } else if (path.startsWith("/download/")) {
                String fname = path.substring("/download/".length());
                if (fname.contains("..") || fname.contains("/")) {
                    writeResponse(rawOut, "403 Forbidden", "text/plain", "Forbidden".getBytes(StandardCharsets.UTF_8), null);
                    return;
                }
                File target = new File(releaseDir, fname);
                if (!target.isFile()) {
                    writeResponse(rawOut, "404 Not Found", "text/plain", "File not found".getBytes(StandardCharsets.UTF_8), null);
                    return;
                }
                streamDownloadFile(rawOut, target);
            } else {
                writeResponse(rawOut, "404 Not Found", "text/plain", "Not Found".getBytes(StandardCharsets.UTF_8), null);
            }
        } catch (Throwable ignored) {
        }
    }

    private void handleInputEvent(Map<String, String> q) {
        String type = q.getOrDefault("t", "");
        int x = parseInt(q.get("x"), 0);
        int y = parseInt(q.get("y"), 0);
        int btn = parseInt(q.get("b"), 0);
        int key = parseInt(q.get("k"), 0);

        SwingUtilities.invokeLater(() -> {
            long when = System.currentTimeMillis();
            switch (type) {
                case "move" -> panel.dispatchEvent(new MouseEvent(panel, MouseEvent.MOUSE_MOVED,
                    when, 0, x, y, 0, false));
                case "down" -> {
                    int swingBtn = (btn == 2) ? MouseEvent.BUTTON3 : MouseEvent.BUTTON1;
                    int mask = (btn == 2) ? MouseEvent.BUTTON3_DOWN_MASK : MouseEvent.BUTTON1_DOWN_MASK;
                    panel.dispatchEvent(new MouseEvent(panel, MouseEvent.MOUSE_PRESSED,
                        when, mask, x, y, 1, false, swingBtn));
                }
                case "key" -> {
                    if (key > 0) {
                        panel.dispatchEvent(new KeyEvent(panel, KeyEvent.KEY_PRESSED,
                            when, 0, key, KeyEvent.CHAR_UNDEFINED));
                    }
                }
            }
        });
    }

    private void streamDownloadFile(OutputStream out, File file) throws Exception {
        long len = file.length();
        String headers = "HTTP/1.1 200 OK\r\n"
            + "Content-Type: application/octet-stream\r\n"
            + "Content-Length: " + len + "\r\n"
            + "Content-Disposition: attachment; filename=\"" + file.getName() + "\"\r\n"
            + "Cache-Control: no-cache\r\n"
            + "Connection: close\r\n\r\n";
        out.write(headers.getBytes(StandardCharsets.UTF_8));
        byte[] buf = new byte[65536];
        try (InputStream in = new BufferedInputStream(new FileInputStream(file))) {
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
            }
        }
        out.flush();
    }

    private void writeResponse(OutputStream out, String status, String contentType,
                               byte[] body, String extraHeader) throws Exception {
        StringBuilder sb = new StringBuilder();
        sb.append("HTTP/1.1 ").append(status).append("\r\n");
        sb.append("Content-Type: ").append(contentType).append("\r\n");
        sb.append("Content-Length: ").append(body.length).append("\r\n");
        sb.append("Cache-Control: no-store, no-cache\r\n");
        if (extraHeader != null) sb.append(extraHeader).append("\r\n");
        sb.append("Connection: close\r\n\r\n");
        out.write(sb.toString().getBytes(StandardCharsets.UTF_8));
        out.write(body);
        out.flush();
    }

    private String formatSizeMb(String name) {
        File f = new File(releaseDir, name);
        if (!f.exists()) return "—";
        double mb = f.length() / (1024.0 * 1024.0);
        if (mb >= 1.0) return String.format("%.1f МБ", mb);
        return String.format("%.0f КБ", f.length() / 1024.0);
    }

    private String buildPortalHtml() {
        String exeSize = formatSizeMb("PlantsVsZombies.exe");
        String liteSize = formatSizeMb("PlantsVsZombies-Lite.exe");
        String jarSize = formatSizeMb("PlantsVsZombies.jar");
        return """
            <!DOCTYPE html>
            <html lang="ru">
            <head>
              <meta charset="UTF-8">
              <meta name="viewport" content="width=device-width, initial-scale=1.0">
              <title>Plants vs. Zombies 3.0 — Deluxe Illustrated Edition (Скачать .EXE)</title>
              <style>
                * { box-sizing: border-box; margin: 0; padding: 0; }
                body {
                  background: radial-gradient(circle at top, #1f3d23, #0f1c12 70%);
                  color: #f6eed8;
                  font-family: system-ui, -apple-system, 'Segoe UI', Roboto, sans-serif;
                  padding: 20px;
                }
                .wrap { max-width: 1200px; margin: 0 auto; }
                .hero {
                  background: linear-gradient(180deg, #5a381d, #3b2412);
                  border: 3px solid #966236;
                  border-radius: 18px;
                  padding: 22px 26px;
                  display: flex;
                  flex-wrap: wrap;
                  align-items: center;
                  justify-content: space-between;
                  gap: 18px;
                  box-shadow: 0 12px 32px rgba(0,0,0,0.45);
                  margin-bottom: 18px;
                }
                .hero h1 { color: #7ef046; font-size: 28px; text-shadow: 0 2px 4px rgba(0,0,0,0.7); }
                .hero p { color: #ffe799; margin-top: 6px; font-size: 15px; }
                .downloads { display: flex; flex-wrap: wrap; gap: 12px; align-items: center; }
                .btn {
                  display: inline-flex; flex-direction: column; align-items: center;
                  text-decoration: none; padding: 12px 20px; border-radius: 12px;
                  font-weight: 700; color: #fff; border: 2px solid #ffe484;
                  box-shadow: 0 5px 14px rgba(0,0,0,0.35); transition: transform 0.12s;
                }
                .btn:hover { transform: translateY(-2px); filter: brightness(1.08); }
                .btn-main { background: linear-gradient(180deg, #4cb838, #2f8520); font-size: 16px; }
                .btn-sec { background: linear-gradient(180deg, #87562d, #5c381b); font-size: 14px; border-color: #d4b07b; }
                .btn span { font-size: 12px; font-weight: 500; color: #eef7df; margin-top: 3px; }
                .stage-box {
                  background: #141c14; border: 3px solid #6e4929; border-radius: 16px;
                  padding: 12px; text-align: center; box-shadow: 0 12px 34px rgba(0,0,0,0.5);
                }
                .stage-label { font-size: 14px; color: #d8cfa8; margin-bottom: 10px; }
                canvas {
                  width: 100%; max-width: 1180px; aspect-ratio: 1180 / 740;
                  border-radius: 10px; cursor: pointer; display: block; margin: 0 auto;
                  background: #1a2c1a;
                }
              </style>
            </head>
            <body>
              <div class="wrap">
                <div class="hero">
                  <div>
                    <h1>🌻 Plants vs. Zombies 3.0 — Deluxe Illustrated Edition!</h1>
                    <p>HD-Иллюстрации [G] • 4 Мира (День, Ночь, Бассейн с водой, Крыша) • Финальный Босс Доктор Зомбосс • 22 растения • Сад Дзен • 12 Достижений!</p>
                  </div>
                  <div class="downloads">
                    <a class="btn btn-main" href="download/PlantsVsZombies.exe" download>
                      ⬇ Скачать PlantsVsZombies.exe (v3.0)
                      <span>Windows x64 • Автономный со встроенной Java 21 + HD-Арт (__EXE_SIZE__)</span>
                    </a>
                    <a class="btn btn-sec" href="download/PlantsVsZombies-Lite.exe" download>
                      ⬇ PlantsVsZombies-Lite.exe (v3.0)
                      <span>Если Java 17+ уже установлена (__LITE_SIZE__)</span>
                    </a>
                    <a class="btn btn-sec" href="download/PlantsVsZombies.jar" download>
                      ⬇ PlantsVsZombies.jar (v3.0)
                      <span>Кроссплатформенный JAR + HD-Арт (__JAR_SIZE__)</span>
                    </a>
                  </div>
                </div>
                <div class="stage-box">
                  <div class="stage-label">🎮 Интерактивное превью запущенного Java-движка v3.0 прямо в браузере (ЛКМ / ПКМ / клавиши 1–9, Q — Удобрение, S — Лопата, G — HD-Арт, H — HP, F — 2x, P — Пауза):</div>
                  <canvas id="screen" width="1180" height="740" tabindex="0"></canvas>
                </div>
              </div>
              <script>
                const canvas = document.getElementById('screen');
                const ctx = canvas.getContext('2d');
                let busy = false;
                function pollFrame() {
                  if (busy) return;
                  busy = true;
                  const img = new Image();
                  img.onload = () => { ctx.drawImage(img, 0, 0, 1180, 740); busy = false; };
                  img.onerror = () => { busy = false; };
                  img.src = 'frame.jpg?ts=' + Date.now();
                }
                setInterval(pollFrame, 65);
                pollFrame();

                function toLogical(e) {
                  const r = canvas.getBoundingClientRect();
                  return {
                    x: Math.round((e.clientX - r.left) * (1180 / r.width)),
                    y: Math.round((e.clientY - r.top) * (740 / r.height))
                  };
                }
                let lastMove = 0;
                canvas.addEventListener('mousemove', e => {
                  const now = Date.now();
                  if (now - lastMove < 45) return;
                  lastMove = now;
                  const p = toLogical(e);
                  fetch(`input?t=move&x=${p.x}&y=${p.y}`).catch(()=>{});
                });
                canvas.addEventListener('mousedown', e => {
                  canvas.focus();
                  const p = toLogical(e);
                  fetch(`input?t=down&x=${p.x}&y=${p.y}&b=${e.button}`).catch(()=>{});
                });
                canvas.addEventListener('contextmenu', e => e.preventDefault());
                window.addEventListener('keydown', e => {
                  if (['Space','ArrowUp','ArrowDown'].includes(e.code)) e.preventDefault();
                  fetch(`input?t=key&k=${e.keyCode}`).catch(()=>{});
                });
              </script>
            </body>
            </html>
            """
            .replace("__EXE_SIZE__", exeSize)
            .replace("__LITE_SIZE__", liteSize)
            .replace("__JAR_SIZE__", jarSize);
    }

    private static Map<String, String> parseQuery(String q) {
        Map<String, String> map = new HashMap<>();
        if (q == null || q.isEmpty()) return map;
        for (String pair : q.split("&")) {
            int eq = pair.indexOf('=');
            if (eq > 0) {
                String k = URLDecoder.decode(pair.substring(0, eq), StandardCharsets.UTF_8);
                String v = URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8);
                map.put(k, v);
            }
        }
        return map;
    }

    private static int parseInt(String s, int def) {
        if (s == null) return def;
        try { return Integer.parseInt(s); } catch (Exception e) { return def; }
    }
}
