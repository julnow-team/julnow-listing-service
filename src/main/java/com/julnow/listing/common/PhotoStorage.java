package com.julnow.listing.common;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

// The photo files, in one folder on this computer. A cloud bucket can replace this class later
@Component
public class PhotoStorage {

    private static final Logger log = LoggerFactory.getLogger(PhotoStorage.class);

    private static final String URL_PREFIX = "/api/listings/photos/";
    // Only names made by save(), so a request can never reach another file
    private static final Pattern NAME = Pattern.compile("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}\\.jpg");

    private final Path folder;

    public PhotoStorage(@Value("${julnow.photos.dir}") String folder) {
        this.folder = Path.of(folder).toAbsolutePath().normalize();
    }

    // Returns the url for the database, without a host
    public String save(byte[] jpeg) {
        String name = UUID.randomUUID() + ".jpg";
        Path file = folder.resolve(name);
        try {
            Files.createDirectories(folder);
            Files.write(file, jpeg, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        } catch (IOException e) {
            // A full disk can leave half a file
            deleteFile(file);
            throw new UncheckedIOException("Could not save a photo", e);
        }
        return URL_PREFIX + name;
    }

    public Optional<byte[]> read(String name) {
        if (!NAME.matcher(name).matches()) {
            return Optional.empty();
        }
        try {
            return Optional.of(Files.readAllBytes(folder.resolve(name)));
        } catch (NoSuchFileException e) {
            return Optional.empty();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read a photo", e);
        }
    }

    // Demo photos are on another website, there is no file to delete
    public void delete(String url) {
        if (!url.startsWith(URL_PREFIX)) {
            return;
        }
        String name = url.substring(URL_PREFIX.length());
        if (NAME.matcher(name).matches()) {
            deleteFile(folder.resolve(name));
        }
    }

    // The row is already gone, so a file that stays is only a warning
    private static void deleteFile(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            log.warn("Could not delete photo {}", file.getFileName(), e);
        }
    }
}
