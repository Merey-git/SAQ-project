package kz.narxoz.saq.service;

import org.jsoup.Jsoup;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.util.*;

public final class PhotoMatch {
    private PhotoMatch() {}

    public static Optional<String> download(String url) {
        try {
            URI uri = URI.create(url);
            String host = uri.getHost();
            if (!"https".equals(uri.getScheme()) || uri.getRawUserInfo() != null || uri.getPort() != -1 && uri.getPort() != 443
                    || host == null || !(Set.of("kolesa-photos.kcdn.online", "krisha-photos.kcdn.online").contains(host)
                    || host.matches("[a-z0-9-]+\\.apollo\\.olxcdn\\.com"))) return Optional.empty();
            var response = Jsoup.connect(uri.toASCIIString()).timeout(3000).followRedirects(false)
                    .ignoreContentType(true).maxBodySize(2_000_001).execute();
            if (response.statusCode() != 200 || response.contentType() == null
                    || !response.contentType().startsWith("image/")) return Optional.empty();
            byte[] bytes = response.bodyAsBytes();
            if (bytes.length > 2_000_000) return Optional.empty();
            try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
                var readers = ImageIO.getImageReaders(input);
                if (!readers.hasNext()) return Optional.empty();
                var reader = readers.next();
                try {
                    reader.setInput(input);
                    int w = reader.getWidth(0), h = reader.getHeight(0);
                    if (w < 32 || h < 32 || (long) w * h > 8_000_000) return Optional.empty();
                    return hash(reader.read(0));
                } finally { reader.dispose(); }
            }
        } catch (java.io.IOException | RuntimeException ignored) {
            return Optional.empty();
        }
    }

    // Horizontal brightness gradients on a 9 by 8 grid, ignoring flat pictures.
    static Optional<String> hash(BufferedImage image) {
        int w = image.getWidth(), h = image.getHeight();
        long bits = 0;
        int edges = 0;
        for (int y = 0; y < 8; y++) {
            int previous = 0;
            for (int x = 0; x < 9; x++) {
                long sum = 0;
                int count = 0;
                for (int j = y*h/8; j < (y+1)*h/8; j++) {
                    for (int i = x*w/9; i < (x+1)*w/9; i++) {
                        int rgb = image.getRGB(i,j);
                        sum += 3*((rgb >> 16)&255) + 6*((rgb >> 8)&255) + (rgb&255);
                        count++;
                    }
                }
                int value = (int)(sum / (10L*count));
                if (x > 0) {
                    bits = (bits << 1) | (previous > value ? 1 : 0);
                    if (Math.abs(previous - value) >= 8) edges++;
                }
                previous = value;
            }
        }
        return edges < 16 || Long.bitCount(bits) < 10 || Long.bitCount(bits) > 54
                ? Optional.empty() : Optional.of("dh:%016x".formatted(bits));
    }

    public static boolean matches(String hash, String stored) {
        long bits = Long.parseUnsignedLong(hash.substring(3), 16);
        for (String item : stored.split(" ")) {
            if (item.matches("dh:[0-9a-f]{16}") &&
                    Long.bitCount(bits ^ Long.parseUnsignedLong(item.substring(3), 16)) <= 4) return true;
        }
        return false;
    }
}
