import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.SplittableRandom;
import javax.imageio.ImageIO;

/** Offline authoring tool. Run from the project root with java tools/assets/weather/PrecipitationTextures.java. */
public final class PrecipitationTextures {
    private static final Path ASSETS = Path.of("common/src/main/resources/assets");

    public static void main(String[] args) throws IOException {
        if (!Files.isDirectory(ASSETS.resolve("luoyu"))) throw new IOException("Run from the Luoyu project root");
        // Tileable motion blur. A continuous distribution permits gaps and small
        // groups rather than allocating one streak to each square of the sheet.
        BufferedImage curtain = new BufferedImage(512, 2048, BufferedImage.TYPE_INT_ARGB);
        SplittableRandom random = new SplittableRandom(0x17c5acL);
        for (int i = 0; i < 106; i++) {
            double x = random.nextDouble(curtain.getWidth());
            double y = random.nextDouble(curtain.getHeight());
            double drift = random.nextDouble(-0.016, 0.022);
            streak(curtain, x, y, drift, random);
            if (random.nextDouble() < 0.21) {
                streak(curtain, x + random.nextDouble(-23, 23), y + random.nextDouble(-85, 85), drift, random);
            }
        }
        save(curtain, "minecraft/textures/environment/rain.png");

        // RainParticle picks one static atlas sprite. Leave room for the particle's
        // original ballistic path. Keep enough texels for a tapered highlight
        // even on the nearest-filtered particle atlas.
        for (int i = 0; i < 4; i++) {
            BufferedImage sprite = new BufferedImage(256, 256, BufferedImage.TYPE_INT_ARGB);
            double x = 125.0 + 3.5 * i;
            double slant = (i - 1.5) * 0.31;
            double w = 6.7 + i * 0.86;
            lens(sprite, x, 228 - 2.2 * i, w, w * (1.24 + (i % 3) * 0.33), slant, 1.0);
            if (i == 1 || i == 3) {
                lens(sprite, x + (i == 1 ? 15 : -20), 239, 3.3, 5.4, -slant, 0.62);
            }
            save(sprite, "luoyu/textures/particle/rain/bead_" + i + ".png");
        }
    }

    private static void streak(BufferedImage image, double x, double y, double drift, SplittableRandom rng) {
        double speed = rng.nextDouble();
        double weight = sq(rng.nextDouble());
        double length = 38 + speed * 96 + weight * 33;
        double focus = 0.73 + weight * 0.86 + rng.nextDouble() * 0.40;
        double peak = (89 + weight * 87) * (1.0 - 0.24 * speed);
        for (int dy = 0; dy < length; dy++) {
            double t = (dy + 0.5) / length;
            double core = Math.exp(-sq((t - 0.113) * 8.2));
            double shoulder = Math.min(1.0, 12.5 * t) * sq(1 - t);
            double sigma = focus * (1 - 0.36 * t + 0.15 * core);
            double center = x + drift * dy;
            for (int px = (int) center - 7; px <= center + 7; px++) {
                double across = (px + 0.5 - center) / sigma;
                double energy = (0.65 + 0.41 * core) * shoulder * Math.exp(-0.5 * sq(across));
                write(image, Math.floorMod(px, image.getWidth()), Math.floorMod((int) y - dy, image.getHeight()),
                        (int) Math.round(peak * energy), 0.48 + 0.25 * weight + 0.25 * core);
            }
        }
    }

    private static void lens(BufferedImage image, double x, double y, double width, double height,
                             double slant, double strength) {
        for (int py = 0; py < image.getHeight(); py++) {
            for (int px = 0; px < image.getWidth(); px++) {
                double v = (py + 0.5 - y) / height;
                double u = ((px + 0.5 - x) / width + v * slant) * (1.0 - 0.32 * v);
                double r = Math.hypot(u, v);
                if (r >= 1.17) continue;
                // The atlas can be alpha tested. Keep the centre connected and
                // concentrate reflection on a short arc on the illuminated side.
                double edge = Math.min(1.0, (1.17 - r) / 0.52);
                double body = Math.exp(-0.98 * sq(r));
                double sky = Math.exp(-sq((v + 0.41 - 0.31 * u * u) * 3.9) - sq((u + 0.17) * 1.85));
                double sun = Math.exp(-sq((u + 0.32) * 6.1) - sq((v + 0.37) * 6.4));
                double caustic = Math.exp(-sq((v - 0.48) * 5.1) - sq((u - 0.19) * 2.82));
                double alpha = 0.25 * body + 0.30 * sky + 0.41 * sun + 0.16 * caustic;
                double light = 0.18 + 0.13 * body + 0.41 * sky + 0.48 * sun + 0.34 * caustic;
                write(image, px, py, (int) Math.round(255 * edge * strength * Math.min(0.95, alpha)), light);
            }
        }
    }

    private static double sq(double x) { return x * x; }

    private static void write(BufferedImage image, int x, int y, int alpha, double light) {
        if (alpha <= (image.getRGB(x, y) >>> 24)) return;
        int v = (int) (155 * Math.min(1, light));
        image.setRGB(x, y, alpha << 24 | (81 + v) << 16 | (101 + v * 9 / 10) << 8 | (121 + v * 5 / 6));
    }

    private static void save(BufferedImage image, String relative) throws IOException {
        Path file = ASSETS.resolve(relative);
        Files.createDirectories(file.getParent());
        if (!ImageIO.write(image, "png", file.toFile())) throw new IOException("Missing PNG encoder");
    }
}
