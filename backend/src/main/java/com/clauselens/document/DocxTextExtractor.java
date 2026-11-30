package com.clauselens.document;

import com.clauselens.exception.ApiException;
import com.clauselens.exception.ErrorCode;
import org.apache.tika.io.TikaInputStream;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.parser.AutoDetectParser;
import org.apache.tika.parser.ParseContext;
import org.apache.tika.parser.Parser;
import org.springframework.stereotype.Component;
import org.xml.sax.SAXException;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/**
 * DOCX extraction through Tika's OOXML parser. Tika emits XHTML; {@link BlockTextContentHandler}
 * converts paragraph boundaries into newlines so the normaliser keeps the document structure.
 */
@Component
public class DocxTextExtractor {

    private final ZipBombGuard zipBombGuard;

    public DocxTextExtractor(ZipBombGuard zipBombGuard) {
        this.zipBombGuard = zipBombGuard;
    }

    public ExtractedText extract(Path path) {
        zipBombGuard.validate(path);
        BlockTextContentHandler handler = new BlockTextContentHandler();
        Parser parser = new AutoDetectParser();
        Metadata metadata = new Metadata();
        try (TikaInputStream input = TikaInputStream.get(path)) {
            parser.parse(input, handler, metadata, new ParseContext());
        } catch (IOException | SAXException ex) {
            throw new ApiException(ErrorCode.CORRUPT_DOCUMENT,
                    "This Word file could not be read. It may be damaged or incomplete.");
        } catch (org.apache.tika.exception.TikaException ex) {
            throw new ApiException(ErrorCode.CORRUPT_DOCUMENT,
                    "This Word file could not be read. It may be damaged or contain an unsupported structure.");
        }
        String text = TextNormalizer.normalize(handler.text());
        return new ExtractedText(text, List.of(), 0, "tika-docx");
    }
}
