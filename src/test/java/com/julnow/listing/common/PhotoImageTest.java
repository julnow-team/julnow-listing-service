package com.julnow.listing.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.julnow.listing.TestPhotos;

class PhotoImageTest {

    // The two top corners after the photo is turned upright
    @ParameterizedTest
    @CsvSource({
            "1, RED, GREEN", "2, GREEN, RED", "3, WHITE, BLUE", "4, BLUE, WHITE",
            "5, RED, BLUE", "6, BLUE, RED", "7, WHITE, GREEN", "8, GREEN, WHITE"
    })
    void turnedPhotoBecomesUpright(int orientation, String topLeft, String topRight) {
        for (ByteOrder order : new ByteOrder[] {ByteOrder.LITTLE_ENDIAN, ByteOrder.BIG_ENDIAN}) {
            BufferedImage result = TestPhotos.decode(
                    PhotoImage.toJpeg(TestPhotos.withExif(TestPhotos.jpeg(), orientation, order)));

            boolean sideways = orientation >= 5;
            assertEquals(sideways ? 40 : 80, result.getWidth());
            assertEquals(sideways ? 80 : 40, result.getHeight());
            assertEquals(topLeft, colorAt(result, 6, 6));
            assertEquals(topRight, colorAt(result, result.getWidth() - 7, 6));
        }
    }

    @Test
    void gpsAndHiddenDataAreGone() {
        byte[] photo = TestPhotos.withExif(TestPhotos.jpeg(), 1, ByteOrder.LITTLE_ENDIAN);
        byte[] script = "<script>alert(1)</script>".getBytes(StandardCharsets.US_ASCII);
        byte[] file = Arrays.copyOf(photo, photo.length + script.length);
        System.arraycopy(script, 0, file, photo.length, script.length);
        assertTrue(TestPhotos.contains(file, TestPhotos.GPS_TEXT));

        byte[] result = PhotoImage.toJpeg(file);

        assertFalse(TestPhotos.contains(result, "Exif"));
        assertFalse(TestPhotos.contains(result, TestPhotos.GPS_TEXT));
        assertFalse(TestPhotos.contains(result, "<script>"));
    }

    // The EXIF block says it is longer than the file, or points outside
    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 9, 4000})
    void brokenTurnFlagIsIgnored(int value) {
        byte[] photo = TestPhotos.withExif(TestPhotos.jpeg(), value, ByteOrder.BIG_ENDIAN);
        assertEquals(80, TestPhotos.decode(PhotoImage.toJpeg(photo)).getWidth());

        // Bytes 16 to 19 are the place of the first EXIF list
        ByteBuffer.wrap(photo).putInt(16, value * 1_000_000);
        assertEquals(80, TestPhotos.decode(PhotoImage.toJpeg(photo)).getWidth());
    }

    @Test
    void bigPhotoIsMadeSmaller() {
        BufferedImage result = TestPhotos.decode(
                PhotoImage.toJpeg(TestPhotos.encode(TestPhotos.corners(3000, 1500), "png")));

        assertEquals(PhotoImage.MAX_SIDE, result.getWidth());
        assertEquals(1024, result.getHeight());
    }

    @Test
    void transparentPngGetsAWhiteBackground() {
        BufferedImage empty = new BufferedImage(20, 20, BufferedImage.TYPE_INT_ARGB);

        assertEquals("WHITE", colorAt(TestPhotos.decode(PhotoImage.toJpeg(TestPhotos.encode(empty, "png"))), 10, 10));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "<svg xmlns=\"http://www.w3.org/2000/svg\"><script>alert(1)</script></svg>",
            "<html><body>hello</body></html>",
            "just text",
            "RIFF1234WEBPVP8 "
    })
    void otherFilesAreNotAllowed(String content) {
        assertError("PHOTO_TYPE_INVALID", content.getBytes(StandardCharsets.US_ASCII));
    }

    // The JDK can read these too
    @ParameterizedTest
    @ValueSource(strings = {"gif", "bmp", "tiff"})
    void otherImageTypesAreNotAllowed(String format) {
        assertError("PHOTO_TYPE_INVALID", TestPhotos.encode(TestPhotos.corners(20, 20), format));
    }

    @Test
    void brokenImageGives400() {
        byte[] png = TestPhotos.encode(TestPhotos.corners(200, 200), "png");
        assertError("VALIDATION_FAILED", Arrays.copyOf(png, png.length / 2));
        assertError("VALIDATION_FAILED", Arrays.copyOf(TestPhotos.jpeg(), 30));
    }

    // A tiny file that says it has 2.5 billion pixels
    @Test
    void tooManyPixelsGive413() {
        byte[] png = TestPhotos.encode(TestPhotos.corners(20, 20), "png");
        ByteBuffer.wrap(png).putInt(16, 50_000).putInt(20, 50_000);

        assertError("PHOTO_TOO_LARGE", png);
    }

    private static void assertError(String code, byte[] file) {
        assertEquals(code, assertThrows(ApiException.class, () -> PhotoImage.toJpeg(file)).getCode());
    }

    // JPEG changes the colors a little
    private static String colorAt(BufferedImage image, int x, int y) {
        Color color = new Color(image.getRGB(x, y));
        boolean red = color.getRed() > 128;
        boolean green = color.getGreen() > 128;
        boolean blue = color.getBlue() > 128;
        if (red && green && blue) {
            return "WHITE";
        }
        return red ? "RED" : green ? "GREEN" : blue ? "BLUE" : "BLACK";
    }
}
