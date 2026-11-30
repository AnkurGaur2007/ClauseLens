package com.clauselens.document;

import java.util.Optional;

public enum SupportedFileType {

    PDF("application/pdf"),
    DOCX("application/vnd.openxmlformats-officedocument.wordprocessingml.document");

    private final String contentType;

    SupportedFileType(String contentType) {
        this.contentType = contentType;
    }

    public String contentType() {
        return contentType;
    }

    public static Optional<SupportedFileType> fromContentType(String contentType) {
        if (contentType == null) {
            return Optional.empty();
        }
        for (SupportedFileType type : values()) {
            if (type.contentType.equalsIgnoreCase(contentType)) {
                return Optional.of(type);
            }
        }
        return Optional.empty();
    }
}
