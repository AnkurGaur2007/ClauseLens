package com.clauselens.document;

import com.clauselens.config.AppProperties;
import com.clauselens.exception.ApiException;
import com.clauselens.exception.ErrorCode;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Enumeration;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;

/**
 * Rejects DOCX archives that would expand unreasonably far (zip bombs), contain path traversal
 * entries, or declare impossible sizes. Runs before any parser touches the archive.
 */
@Component
public class ZipBombGuard {

    private static final int MAX_ENTRIES = 5_000;

    private final AppProperties properties;

    public ZipBombGuard(AppProperties properties) {
        this.properties = properties;
    }

    public void validate(Path path) {
        long totalUncompressed = 0;
        long totalCompressed = 0;
        int entries = 0;
        try (ZipFile zip = new ZipFile(path.toFile())) {
            Enumeration<? extends ZipEntry> iterator = zip.entries();
            while (iterator.hasMoreElements()) {
                ZipEntry entry = iterator.nextElement();
                String name = entry.getName();
                if (name.startsWith("/") || name.contains("..")) {
                    throw rejected("This Word file contains an unsafe file path and was rejected.");
                }
                if (entry.isDirectory()) {
                    continue;
                }
                entries++;
                if (entries > MAX_ENTRIES) {
                    throw rejected("This Word file contains too many parts to process safely.");
                }
                long size = entry.getSize();
                long compressedSize = entry.getCompressedSize();
                if (size < 0 || compressedSize < 0) {
                    throw rejected("This Word file declares an invalid size and was rejected.");
                }
                totalUncompressed += size;
                totalCompressed += compressedSize;
                if (totalUncompressed > properties.limits().docxMaxUncompressedBytes()) {
                    throw rejected("This Word file expands to more data than ClauseLens can safely process.");
                }
            }
        } catch (ZipException ex) {
            throw new ApiException(ErrorCode.CORRUPT_DOCUMENT,
                    "This Word file is damaged or is not a valid DOCX document.");
        } catch (IOException ex) {
            throw new ApiException(ErrorCode.CORRUPT_DOCUMENT,
                    "We could not read this Word file. It may be damaged or incomplete.");
        }
        int maxRatio = properties.limits().docxMaxCompressionRatio();
        if (totalCompressed > 0 && totalUncompressed / totalCompressed > maxRatio) {
            throw rejected("This Word file is compressed far beyond a normal document and was rejected.");
        }
    }

    private ApiException rejected(String message) {
        return new ApiException(ErrorCode.DOCX_ARCHIVE_REJECTED, message);
    }
}
