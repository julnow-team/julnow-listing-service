package com.julnow.listing.common;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Iterator;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.Semaphore;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;

import org.springframework.http.HttpStatus;

// Checks an uploaded photo and saves it again as a new JPEG, so GPS and other hidden data are gone
public final class PhotoImage {

    static final int MAX_SIDE = 2048;
    private static final long MAX_PIXELS = 25_000_000;
    private static final float QUALITY = 0.85f;
    private static final Set<String> FORMATS = Set.of("jpeg", "png");

    // A big photo needs up to 200 MB while it is open, so only two at a time
    private static final Semaphore OPEN_PHOTOS = new Semaphore(2);

    private static final int EXIF = 0x45786966;
    private static final int ORIENTATION_TAG = 0x0112;

    private PhotoImage() {
    }

    // The type comes from the content, never from the file name
    public static byte[] toJpeg(byte[] file) {
        OPEN_PHOTOS.acquireUninterruptibly();
        try (ImageInputStream input = new MemoryCacheImageInputStream(new ByteArrayInputStream(file))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            ImageReader reader = readers.hasNext() ? readers.next() : null;
            if (reader == null || !FORMATS.contains(reader.getFormatName().toLowerCase(Locale.ROOT))) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "PHOTO_TYPE_INVALID", "Only JPEG and PNG photos are allowed");
            }
            try {
                reader.setInput(input, true, true);
                // Read from the header, before the pixels are opened
                if ((long) reader.getWidth(0) * reader.getHeight(0) > MAX_PIXELS) {
                    throw new ApiException(HttpStatus.CONTENT_TOO_LARGE, "PHOTO_TOO_LARGE",
                            "A photo can have at most 25 million pixels");
                }
                return write(draw(reader.read(0), orientation(file)));
            } finally {
                reader.dispose();
            }
        } catch (ApiException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            // A broken file can throw almost anything in the image reader
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "file: is not a readable photo");
        } finally {
            OPEN_PHOTOS.release();
        }
    }

    // Turned upright, made smaller when needed, on a white background
    private static BufferedImage draw(BufferedImage photo, int orientation) {
        double scale = Math.min(1, (double) MAX_SIDE / Math.max(photo.getWidth(), photo.getHeight()));
        int width = Math.max(1, (int) Math.round(photo.getWidth() * scale));
        int height = Math.max(1, (int) Math.round(photo.getHeight() * scale));
        boolean sideways = orientation >= 5;

        BufferedImage result = new BufferedImage(sideways ? height : width, sideways ? width : height,
                BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = result.createGraphics();
        try {
            graphics.setColor(Color.WHITE);
            graphics.fillRect(0, 0, result.getWidth(), result.getHeight());
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.transform(turn(orientation, width, height));
            graphics.drawImage(photo, 0, 0, width, height, null);
        } finally {
            graphics.dispose();
        }
        return result;
    }

    // The 8 values of the EXIF orientation. 1 is upright, 6 and 8 are a phone held upright
    private static AffineTransform turn(int orientation, int width, int height) {
        return switch (orientation) {
            case 2 -> new AffineTransform(-1, 0, 0, 1, width, 0);
            case 3 -> new AffineTransform(-1, 0, 0, -1, width, height);
            case 4 -> new AffineTransform(1, 0, 0, -1, 0, height);
            case 5 -> new AffineTransform(0, 1, 1, 0, 0, 0);
            case 6 -> new AffineTransform(0, 1, -1, 0, height, 0);
            case 7 -> new AffineTransform(0, -1, -1, 0, height, width);
            case 8 -> new AffineTransform(0, -1, 1, 0, 0, width);
            default -> new AffineTransform();
        };
    }

    private static byte[] write(BufferedImage photo) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        try (MemoryCacheImageOutputStream output = new MemoryCacheImageOutputStream(bytes)) {
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(QUALITY);
            writer.setOutput(output);
            writer.write(null, new IIOImage(photo, null, null), param);
        } finally {
            writer.dispose();
        }
        return bytes.toByteArray();
    }

    // Finds the EXIF block of a JPEG. No block or a broken one counts as upright
    private static int orientation(byte[] file) {
        ByteBuffer data = ByteBuffer.wrap(file);
        try {
            int position = 2;
            while (data.get(position) == (byte) 0xFF) {
                int marker = data.get(position + 1) & 0xFF;
                int length = data.getShort(position + 2) & 0xFFFF;
                if (marker == 0xE1 && data.getInt(position + 4) == EXIF) {
                    return readOrientation(data.slice(position + 10, length - 8));
                }
                // The pixels start here
                if (marker == 0xDA || length < 2) {
                    return 1;
                }
                position += 2 + length;
            }
        } catch (IndexOutOfBoundsException e) {
            return 1;
        }
        return 1;
    }

    private static int readOrientation(ByteBuffer exif) {
        exif.order(exif.getShort(0) == 0x4949 ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN);
        int start = exif.getInt(4);
        int count = exif.getShort(start) & 0xFFFF;
        for (int i = 0; i < count; i++) {
            int entry = start + 2 + i * 12;
            if (exif.getShort(entry) == ORIENTATION_TAG) {
                int value = exif.getShort(entry + 8);
                return value >= 1 && value <= 8 ? value : 1;
            }
        }
        return 1;
    }
}
