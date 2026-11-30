package com.clauselens.document;

import java.nio.file.Path;

/** A file written to configured storage. {@code relativePath} is what the database records. */
public record StoredFile(String relativePath, long sizeBytes, Path path) {
}
