package pvz.core;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.InputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class AssetLoader {
    private static final Map<String, BufferedImage> CACHE = new ConcurrentHashMap<>();
    private static final BufferedImage MISSING = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);

    private AssetLoader() {}

    public static BufferedImage get(String fileName) {
        BufferedImage cached = CACHE.get(fileName);
        if (cached != null) {
            return cached == MISSING ? null : cached;
        }
        BufferedImage loaded = loadInternal(fileName);
        CACHE.put(fileName, loaded != null ? loaded : MISSING);
        return loaded;
    }

    private static BufferedImage loadInternal(String fileName) {
        try (InputStream in = AssetLoader.class.getResourceAsStream("/assets/" + fileName)) {
            if (in != null) {
                return ImageIO.read(in);
            }
        } catch (Exception ignored) {
        }
        File devFile = new File("src/main/resources/assets/" + fileName);
        if (devFile.isFile()) {
            try {
                return ImageIO.read(devFile);
            } catch (Exception ignored) {
            }
        }
        return null;
    }
}
