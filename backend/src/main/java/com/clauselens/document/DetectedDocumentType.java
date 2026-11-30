package com.clauselens.document;

/**
 * Result of content-based detection. {@code supportedType} is null when the bytes are not a
 * format ClauseLens can read.
 */
public record DetectedDocumentType(String mediaType, SupportedFileType supportedType) {

    public boolean supported() {
        return supportedType != null;
    }
}
