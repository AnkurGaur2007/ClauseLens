package com.clauselens.document;

import com.clauselens.exception.ApiException;
import com.clauselens.exception.ErrorCode;
import org.apache.tika.Tika;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Enumeration;
import java.util.Locale;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Detects the real file type from its bytes. The filename and the client-supplied MIME type are
 * never consulted: files are stored under random UUID names and detection reads the content only,
 * so renaming {@code virus.exe} to {@code rent.pdf} changes nothing.
 */
@Component
public class FileTypeDetector {

    private static final String ZIP = "application/zip";
    private static final String GENERIC_OOXML = "application/x-tika-ooxml";
    private static final String DOCX = SupportedFileType.DOCX.contentType();
    private static final Set<String> ZIP_CONTAINERS = Set.of(ZIP, GENERIC_OOXML, "application/x-tika-ooxml-protected");
    private static final String DOCX_MAIN_PART = "word/document.xml";

    private final Tika tika = new Tika();

    public DetectedDocumentType detect(Path path) {
        String mediaType;
        try (InputStream input = Files.newInputStream(path)) {
            mediaType = tika.detect(input);
        } catch (IOException ex) {
            throw new ApiException(ErrorCode.CORRUPT_DOCUMENT,
                    "We could not read that file. It may be damaged or incomplete.");
        }
        String normalized = mediaType == null ? "application/octet-stream" : mediaType.toLowerCase(Locale.ROOT);

        if ("application/pdf".equals(normalized)) {
            return new DetectedDocumentType(normalized, SupportedFileType.PDF);
        }
        if (DOCX.equals(normalized)) {
            return new DetectedDocumentType(normalized, SupportedFileType.DOCX);
        }
        if (normalized.contains("encrypted") || normalized.contains("protected")) {
            throw new ApiException(ErrorCode.ENCRYPTED_DOCUMENT,
                    "This document is password-protected. Remove the password and upload it again.");
        }
        if (ZIP_CONTAINERS.contains(normalized) && containsDocxMainPart(path)) {
            // Some DOCX files are detected as a generic OOXML or ZIP container.
            return new DetectedDocumentType(DOCX, SupportedFileType.DOCX);
        }
        return new DetectedDocumentType(normalized, null);
    }

    public String friendlyLabel(String mediaType) {
        if (mediaType == null) {
            return "an unknown file type";
        }
        return switch (mediaType) {
            case "application/x-msdownload", "application/x-dosexec", "application/vnd.microsoft.portable-executable" ->
                    "a Windows executable";
            case ZIP -> "a ZIP archive";
            case "application/x-rar-compressed" -> "a RAR archive";
            case "application/msword" -> "an older .doc Word file";
            case "application/vnd.oasis.opendocument.text" -> "an OpenDocument text file";
            case "application/rtf", "text/rtf" -> "an RTF file";
            case "text/plain" -> "a plain text file";
            case "text/html" -> "an HTML file";
            case "image/png" -> "a PNG image";
            case "image/jpeg" -> "a JPEG image";
            case "image/tiff" -> "a TIFF image";
            default -> "an unsupported file type";
        };
    }

    private boolean containsDocxMainPart(Path path) {
        try (ZipFile zip = new ZipFile(path.toFile())) {
            Enumeration<? extends ZipEntry> entries = zip.entries();
            boolean hasContentTypes = false;
            boolean hasMainPart = false;
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                if ("[Content_Types].xml".equals(entry.getName())) {
                    hasContentTypes = true;
                }
                if (DOCX_MAIN_PART.equals(entry.getName())) {
                    hasMainPart = true;
                }
                if (hasContentTypes && hasMainPart) {
                    return true;
                }
            }
            return false;
        } catch (IOException ex) {
            return false;
        }
    }
}
