package com.clauselens.document;

import com.clauselens.config.AppProperties;
import com.clauselens.exception.ApiException;
import com.clauselens.exception.ErrorCode;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Extracts PDF text page by page (so page numbers survive) using PDFBox, then normalises each page
 * independently and records the page-to-text offsets of the joined document.
 */
@Component
public class PdfTextExtractor {

    private final AppProperties properties;

    public PdfTextExtractor(AppProperties properties) {
        this.properties = properties;
    }

    /** Fast pre-flight check used during upload so users get immediate, specific feedback. */
    public int validate(Path path) {
        try (PDDocument document = Loader.loadPDF(path.toFile())) {
            if (document.isEncrypted()) {
                throw encrypted();
            }
            int pages = document.getNumberOfPages();
            int limit = properties.limits().maxPdfPages();
            if (pages > limit) {
                throw new ApiException(ErrorCode.TOO_MANY_PAGES,
                        "This PDF has " + pages + " pages; the limit is " + limit + ".");
            }
            return pages;
        } catch (InvalidPasswordException ex) {
            throw encrypted();
        } catch (IOException ex) {
            throw new ApiException(ErrorCode.CORRUPT_DOCUMENT,
                    "This PDF could not be read. It may be damaged or incomplete.");
        }
    }

    public ExtractedText extract(Path path) {
        try (PDDocument document = Loader.loadPDF(path.toFile())) {
            if (document.isEncrypted()) {
                throw encrypted();
            }
            int pageCount = document.getNumberOfPages();
            int limit = properties.limits().maxPdfPages();
            if (pageCount > limit) {
                throw new ApiException(ErrorCode.TOO_MANY_PAGES,
                        "This PDF has " + pageCount + " pages; the limit is " + limit + ".");
            }

            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            stripper.setLineSeparator("\n");

            StringBuilder joined = new StringBuilder();
            List<PageRange> ranges = new ArrayList<>();
            for (int page = 1; page <= pageCount; page++) {
                stripper.setStartPage(page);
                stripper.setEndPage(page);
                String pageText = TextNormalizer.normalize(stripper.getText(document));
                if (pageText.isBlank()) {
                    continue;
                }
                if (!joined.isEmpty()) {
                    joined.append("\n\n");
                }
                int start = joined.length();
                joined.append(pageText);
                ranges.add(new PageRange(page, start, joined.length()));
            }
            return new ExtractedText(joined.toString(), List.copyOf(ranges), pageCount, "pdfbox");
        } catch (InvalidPasswordException ex) {
            throw encrypted();
        } catch (IOException ex) {
            throw new ApiException(ErrorCode.CORRUPT_DOCUMENT,
                    "This PDF could not be read. It may be damaged or incomplete.");
        }
    }

    private ApiException encrypted() {
        return new ApiException(ErrorCode.ENCRYPTED_DOCUMENT,
                "This PDF is password-protected. Remove the password and upload it again.");
    }
}
