package com.clauselens.document;

import com.clauselens.config.AppProperties;
import com.clauselens.exception.ApiException;
import com.clauselens.exception.ErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.UUID;

/**
 * Upload storage: random UUID filenames in a directory outside any web root, never served
 * statically and never executed. The size limit is enforced while streaming, not after writing.
 */
@Component
public class StoredFileService {

    private static final Logger log = LoggerFactory.getLogger(StoredFileService.class);
    private static final String FILES_DIR = "files";
    private static final int BUFFER_SIZE = 16 * 1024;

    private final Path root;
    private final Path filesDirectory;

    public StoredFileService(AppProperties properties) {
        this.root = properties.storage().root().toAbsolutePath().normalize();
        this.filesDirectory = root.resolve(FILES_DIR);
        try {
            Files.createDirectories(filesDirectory);
        } catch (IOException ex) {
            throw new IllegalStateException("Cannot create the configured storage directory.", ex);
        }
    }

    public StoredFile store(InputStream input, long maxBytes) {
        String name = UUID.randomUUID().toString();
        Path target = filesDirectory.resolve(name);
        long total = 0;
        try (OutputStream output = Files.newOutputStream(target,
                StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
            byte[] buffer = new byte[BUFFER_SIZE];
            int read;
            while ((read = input.read(buffer)) != -1) {
                total += read;
                if (total > maxBytes) {
                    output.close();
                    Files.deleteIfExists(target);
                    throw tooLarge(maxBytes);
                }
                output.write(buffer, 0, read);
            }
        } catch (IOException ex) {
            deleteQuietly(target);
            throw new ApiException(ErrorCode.INTERNAL_ERROR,
                    "The upload could not be stored. Please try again.");
        }
        if (total == 0) {
            deleteQuietly(target);
            throw new ApiException(ErrorCode.EMPTY_FILE,
                    "That file is empty. Choose a PDF or DOCX file with content.");
        }
        return new StoredFile(FILES_DIR + "/" + name, total, target);
    }

    public Path resolve(String relativePath) {
        Path resolved = root.resolve(relativePath).normalize();
        if (!resolved.startsWith(root)) {
            throw new IllegalStateException("Storage path escapes the configured root.");
        }
        return resolved;
    }

    public void delete(String relativePath) {
        if (relativePath == null || relativePath.isBlank()) {
            return;
        }
        try {
            Files.deleteIfExists(resolve(relativePath));
        } catch (IOException ex) {
            log.warn("Could not delete a stored file (path={}).", relativePath, ex);
        }
    }

    private ApiException tooLarge(long maxBytes) {
        long megabytes = Math.max(1, maxBytes / (1024 * 1024));
        return new ApiException(ErrorCode.PAYLOAD_TOO_LARGE,
                "That file is larger than the " + megabytes + " MB limit.",
                java.util.Map.of("maxFileSizeBytes", maxBytes));
    }

    private void deleteQuietly(Path target) {
        try {
            Files.deleteIfExists(target);
        } catch (IOException ignored) {
            // The original failure is the one worth reporting.
        }
    }
}
