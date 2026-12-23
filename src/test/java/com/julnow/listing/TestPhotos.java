package com.julnow.listing;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import javax.imageio.ImageIO;

// Makes small photos for a test
public final class TestPhotos {

    public static final String GPS_TEXT = "GPS 11.5564 104.9282";

    private TestPhotos() {
    }

    public static byte[] jpeg() {
        return encode(corners(80, 40), "jpeg");
    }

    // Red and green on top, blue and white below
    public static BufferedImage corners(int width, int height) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                boolean left = x < width / 2;
                boolean top = y < height / 2;
                Color color = top ? (left ? Color.RED : Color.GREEN) : (left ? Color.BLUE : Color.WHITE);
                image.setRGB(x, y, color.getRGB());
            }
        }
        return image;
    }

    public static byte[] encode(BufferedImage image, String format) {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            ImageIO.write(image, format, bytes);
            return bytes.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static BufferedImage decode(byte[] file) {
        try {
            return ImageIO.read(new ByteArrayInputStream(file));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // Puts an EXIF block with the turn flag and a GPS text right after the start of the JPEG
    public static byte[] withExif(byte[] jpeg, int orientation, ByteOrder order) {
        byte[] gps = GPS_TEXT.getBytes(StandardCharsets.US_ASCII);
        ByteBuffer tiff = ByteBuffer.allocate(26 + gps.length).order(order);
        tiff.putShort((short) (order == ByteOrder.LITTLE_ENDIAN ? 0x4949 : 0x4D4D));
        tiff.putShort((short) 42).putInt(8).putShort((short) 1);
        tiff.putShort((short) 0x0112).putShort((short) 3).putInt(1).putShort((short) orientation).putShort((short) 0);
        tiff.putInt(0).put(gps);

        ByteBuffer result = ByteBuffer.allocate(jpeg.length + 10 + tiff.capacity());
        result.put(jpeg, 0, 2);
        result.putShort((short) 0xFFE1).putShort((short) (8 + tiff.capacity()));
        result.put("Exif\0\0".getBytes(StandardCharsets.US_ASCII)).put(tiff.array());
        result.put(jpeg, 2, jpeg.length - 2);
        return result.array();
    }

    public static boolean contains(byte[] file, String text) {
        return new String(file, StandardCharsets.ISO_8859_1).contains(text);
    }

    public static List<String> filesIn(String folder) {
        Path path = Path.of(folder);
        if (!Files.exists(path)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(path)) {
            return files.map(file -> file.getFileName().toString()).sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
