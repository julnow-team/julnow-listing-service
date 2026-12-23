package com.julnow.listing.common;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.julnow.listing.TestPhotos;

class PhotoStorageTest {

    private static final String PREFIX = "/api/listings/photos/";

    @TempDir
    private Path temp;

    @Test
    void savesReadsAndDeletes() {
        Path folder = temp.resolve("new/uploads");
        PhotoStorage storage = new PhotoStorage(folder.toString());

        String url = storage.save(new byte[] {1, 2, 3});
        assertTrue(url.matches(PREFIX + "[0-9a-f-]{36}\\.jpg"), url);
        String name = url.substring(PREFIX.length());
        assertArrayEquals(new byte[] {1, 2, 3}, storage.read(name).orElseThrow());

        storage.delete(url);
        assertTrue(storage.read(name).isEmpty());
        assertEquals(List.of(), TestPhotos.filesIn(folder.toString()));
        // Twice is fine
        storage.delete(url);
    }

    @ParameterizedTest
    @ValueSource(strings = {"secret.txt", "../secret.txt", "..\\secret.txt", "", ".", "nul", "C:\\secret.txt", "a\0b"})
    void neverLeavesTheFolder(String name) throws Exception {
        Path folder = Files.createDirectory(temp.resolve("uploads"));
        Path outside = Files.writeString(temp.resolve("secret.txt"), "secret");
        Path inside = Files.writeString(folder.resolve("secret.txt"), "secret");
        PhotoStorage storage = new PhotoStorage(folder.toString());

        assertTrue(storage.read(name).isEmpty());
        storage.delete(PREFIX + name);
        storage.delete("https://img.test/" + name);
        assertTrue(Files.exists(outside));
        assertTrue(Files.exists(inside));
    }

    // The folder can't be made because a file has its name
    @Test
    void saveFailsWhenTheFolderIsNotThere() throws Exception {
        Path file = Files.writeString(temp.resolve("uploads"), "x");

        assertThrows(UncheckedIOException.class, () -> new PhotoStorage(file.toString()).save(new byte[] {1}));
    }
}
