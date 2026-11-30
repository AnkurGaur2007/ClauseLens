package com.clauselens.service;

import com.clauselens.config.AppProperties;
import com.clauselens.document.DetectedDocumentType;
import com.clauselens.document.DocumentExtractionService;
import com.clauselens.document.DocumentPipeline;
import com.clauselens.document.FileTypeDetector;
import com.clauselens.document.PipelineProperties;
import com.clauselens.document.StoredFile;
import com.clauselens.document.StoredFileService;
import com.clauselens.document.SupportedFileType;
import com.clauselens.document.TextNormalizer;
import com.clauselens.dto.DocumentDetailDto;
import com.clauselens.dto.DocumentSummaryDto;
import com.clauselens.dto.DocumentTextDto;
import com.clauselens.dto.ExtractionInfoDto;
import com.clauselens.dto.PageMetaDto;
import com.clauselens.dto.PageOffsetDto;
import com.clauselens.dto.PasteTextRequest;
import com.clauselens.entity.AppUser;
import com.clauselens.entity.Document;
import com.clauselens.entity.DocumentSourceType;
import com.clauselens.entity.DocumentText;
import com.clauselens.entity.ProcessingStatus;
import com.clauselens.exception.ApiException;
import com.clauselens.exception.ErrorCode;
import com.clauselens.repository.AppUserRepository;
import com.clauselens.repository.ClauseRepository;
import com.clauselens.repository.DocumentPageRepository;
import com.clauselens.repository.DocumentRepository;
import com.clauselens.repository.DocumentTextRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class DocumentService {

    private static final int MAX_TITLE_LENGTH = 200;
    private static final int MAX_FILENAME_LENGTH = 255;

    /** A page of documents plus the pagination metadata for the envelope. */
    public record DocumentList(List<DocumentSummaryDto> items, PageMetaDto page) {
    }

    private final AppUserRepository users;
    private final DocumentRepository documents;
    private final DocumentTextRepository documentTexts;
    private final DocumentPageRepository documentPages;
    private final ClauseRepository clauses;
    private final AnalysisCleanup analysisCleanup;
    private final StoredFileService storage;
    private final FileTypeDetector fileTypeDetector;
    private final DocumentExtractionService extractionService;
    private final DocumentPipeline pipeline;
    private final PipelineProperties pipelineProperties;
    private final AppProperties properties;

    public DocumentService(AppUserRepository users, DocumentRepository documents,
                           DocumentTextRepository documentTexts, DocumentPageRepository documentPages,
                           ClauseRepository clauses, AnalysisCleanup analysisCleanup, StoredFileService storage,
                           FileTypeDetector fileTypeDetector,
                           DocumentExtractionService extractionService, DocumentPipeline pipeline,
                           PipelineProperties pipelineProperties, AppProperties properties) {
        this.users = users;
        this.documents = documents;
        this.documentTexts = documentTexts;
        this.documentPages = documentPages;
        this.clauses = clauses;
        this.analysisCleanup = analysisCleanup;
        this.storage = storage;
        this.fileTypeDetector = fileTypeDetector;
        this.extractionService = extractionService;
        this.pipeline = pipeline;
        this.pipelineProperties = pipelineProperties;
        this.properties = properties;
    }

    /**
     * Stores the upload, verifies the real content type, persists the document, and queues the
     * pipeline. Deliberately not transactional: the row must be committed before the async
     * worker can see it.
     */
    public DocumentSummaryDto upload(UUID userId, MultipartFile file) {
        AppUser user = requireUser(userId);
        StoredFile stored;
        try (InputStream input = file.getInputStream()) {
            stored = storage.store(input, properties.limits().maxFileSizeBytes());
        } catch (IOException ex) {
            throw new ApiException(ErrorCode.INTERNAL_ERROR,
                    "The upload could not be read. Please try again.");
        }

        try {
            DetectedDocumentType detected = fileTypeDetector.detect(stored.path());
            if (!detected.supported()) {
                throw new ApiException(ErrorCode.UNSUPPORTED_FILE_TYPE,
                        "ClauseLens can only read PDF and DOCX files. This file looks like "
                                + fileTypeDetector.friendlyLabel(detected.mediaType()) + ".",
                        Map.of("detectedMediaType", detected.mediaType()));
            }
            SupportedFileType type = detected.supportedType();
            Integer pageCount = extractionService.validateForUpload(stored.path(), type);

            String filename = sanitizeFilename(file.getOriginalFilename());
            Document document = new Document(user, titleFromFilename(filename), filename, type.contentType());
            document.setSourceType(DocumentSourceType.FILE);
            document.setStoragePath(stored.relativePath());
            document.setFileSizeBytes(stored.sizeBytes());
            document.setPageCount(pageCount);
            document = documents.save(document);

            pipeline.submit(document.getId());
            return toSummary(document);
        } catch (RuntimeException ex) {
            storage.delete(stored.relativePath());
            throw ex;
        }
    }

    public DocumentSummaryDto submitText(UUID userId, PasteTextRequest request) {
        AppUser user = requireUser(userId);
        String text = TextNormalizer.normalize(request.text());
        if (text.isBlank()) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "Paste or type some agreement text first.");
        }
        if (text.length() > properties.limits().maxPastedTextChars()) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED,
                    "Pasted text must be " + properties.limits().maxPastedTextChars()
                            + " characters or fewer.",
                    Map.of("maxCharacters", properties.limits().maxPastedTextChars()));
        }

        Document document = new Document(user, titleFromPastedText(request.title(), text), null, "text/plain");
        document.setSourceType(DocumentSourceType.PASTED);
        document = documents.save(document);

        documentTexts.save(new DocumentText(document.getId(), text, text.length(),
                TextNormalizer.wordCount(text), "pasted-text"));

        pipeline.submit(document.getId());
        return toSummary(document);
    }

    /** 1-based pagination, optional title search, sortable by uploadedAt or title. */
    @Transactional(readOnly = true)
    public DocumentList list(UUID userId, int page, int size, String search, String sort, String direction) {
        AppUser user = requireUser(userId);
        String sortField = "title".equalsIgnoreCase(sort) ? "title" : "uploadedAt";
        Sort.Direction sortDirection = "asc".equalsIgnoreCase(direction)
                ? Sort.Direction.ASC
                : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(page - 1, size,
                Sort.by(sortDirection, sortField).and(Sort.by(Sort.Direction.ASC, "id")));
        Page<Document> result = search == null || search.isBlank()
                ? documents.findByUser(user, pageable)
                : documents.findByUserAndTitleContainingIgnoreCase(user, search.strip(), pageable);
        return new DocumentList(
                result.getContent().stream().map(this::toSummary).toList(),
                PageMetaDto.of(result));
    }

    @Transactional(readOnly = true)
    public DocumentDetailDto get(UUID userId, UUID documentId) {
        AppUser user = requireUser(userId);
        return toDetail(requireScopedDocument(documentId, user));
    }

    @Transactional(readOnly = true)
    public DocumentTextDto getText(UUID userId, UUID documentId) {
        AppUser user = requireUser(userId);
        Document document = requireScopedDocument(documentId, user);
        DocumentText text = documentTexts.findByDocumentId(documentId)
                .orElseThrow(() -> new ApiException(ErrorCode.DOCUMENT_NOT_READY,
                        document.getProcessingStatus() == ProcessingStatus.FAILED
                                ? "No text was extracted because processing failed."
                                : "The extracted text is not ready yet. Check the processing status."));
        List<PageOffsetDto> pages = documentPages.findByDocumentIdOrderByPageNumberAsc(documentId).stream()
                .map(page -> new PageOffsetDto(page.getPageNumber(), page.getStartOffset(), page.getEndOffset()))
                .toList();
        return new DocumentTextDto(documentId, text.getContent(), pages, new ExtractionInfoDto(
                text.getExtractionMethod(), text.getCharCount(), text.getWordCount(), text.getExtractedAt()));
    }

    /**
     * Re-queues a failed document. Not transactional: the UPLOADED status must be committed before
     * the async worker reads the row.
     */
    public DocumentDetailDto retry(UUID userId, UUID documentId) {
        AppUser user = requireUser(userId);
        Document document = requireScopedDocument(documentId, user);
        if (document.getProcessingStatus() != ProcessingStatus.FAILED) {
            throw new ApiException(ErrorCode.DOCUMENT_NOT_RETRYABLE,
                    "Only a document that failed processing can be retried.");
        }
        document.setProcessingStatus(ProcessingStatus.UPLOADED);
        document.setFailureReason(null);
        document.setCompletedAt(null);
        documents.saveAndFlush(document);
        pipeline.submit(documentId);
        return toDetail(document);
    }

    @Transactional
    public void delete(UUID userId, UUID documentId) {
        AppUser user = requireUser(userId);
        Document document = requireScopedDocument(documentId, user);
        String storagePath = document.getStoragePath();
        // Delete children explicitly so deletion behaves identically on PostgreSQL and on the
        // H2 test fallback, where the database-level cascade is absent.
        analysisCleanup.deleteForDocument(documentId);
        clauses.clearParentsByDocumentId(documentId);
        clauses.deleteByDocumentId(documentId);
        documentPages.deleteByDocumentId(documentId);
        documentTexts.findByDocumentId(documentId).ifPresent(documentTexts::delete);
        documents.delete(document);
        documents.flush();
        if (storagePath != null) {
            // Remove the file only once the rows are gone; a failed delete leaves DB and disk intact.
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    storage.delete(storagePath);
                }
            });
        }
    }

    /** Ownership check shared by clause/analysis endpoints so later controllers cannot forget it. */
    @Transactional(readOnly = true)
    public void ensureOwned(UUID userId, UUID documentId) {
        AppUser user = requireUser(userId);
        requireScopedDocument(documentId, user);
    }

    private Document requireScopedDocument(UUID documentId, AppUser user) {
        // Scoping by owner means another user's document is indistinguishable from a missing one.
        return documents.findByIdAndUser(documentId, user)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Document not found."));
    }

    private AppUser requireUser(UUID userId) {
        return users.findById(userId)
                .orElseThrow(() -> new ApiException(ErrorCode.AUTH_REQUIRED, "Sign in to continue."));
    }

    private DocumentSummaryDto toSummary(Document document) {
        return new DocumentSummaryDto(
                document.getId(),
                document.getTitle(),
                document.getOriginalFilename(),
                document.getContentType(),
                document.getSourceType().name(),
                document.getFileSizeBytes(),
                document.getPageCount(),
                document.getProcessingStatus().name(),
                settled(document),
                document.getFailureReason(),
                document.getUploadedAt(),
                document.getCompletedAt());
    }

    private DocumentDetailDto toDetail(Document document) {
        DocumentText text = documentTexts.findByDocumentId(document.getId()).orElse(null);
        ExtractionInfoDto extraction = text == null ? null : new ExtractionInfoDto(
                text.getExtractionMethod(), text.getCharCount(), text.getWordCount(), text.getExtractedAt());
        return new DocumentDetailDto(
                document.getId(),
                document.getTitle(),
                document.getOriginalFilename(),
                document.getContentType(),
                document.getSourceType().name(),
                document.getFileSizeBytes(),
                document.getPageCount(),
                document.getProcessingStatus().name(),
                settled(document),
                document.getFailureReason(),
                document.getUploadedAt(),
                document.getCompletedAt(),
                extraction);
    }

    /**
     * The client stops polling when the document failed, fully completed, or reached the resting
     * state of the last enabled stage (EXTRACTED while only extraction is enabled).
     */
    private boolean settled(Document document) {
        ProcessingStatus status = document.getProcessingStatus();
        return status == ProcessingStatus.FAILED
                || status == ProcessingStatus.COMPLETED
                || status == pipelineProperties.restingStatus();
    }

    private static String sanitizeFilename(String raw) {
        if (raw == null) {
            return null;
        }
        String name = raw.replace('\\', '/');
        int slash = name.lastIndexOf('/');
        if (slash >= 0) {
            name = name.substring(slash + 1);
        }
        name = name.replaceAll("\\p{Cntrl}", "").strip();
        if (name.isEmpty()) {
            return null;
        }
        return name.length() <= MAX_FILENAME_LENGTH ? name : name.substring(0, MAX_FILENAME_LENGTH);
    }

    private static String titleFromFilename(String filename) {
        if (filename == null || filename.isBlank()) {
            return "Untitled agreement";
        }
        int dot = filename.lastIndexOf('.');
        String base = dot > 0 ? filename.substring(0, dot) : filename;
        return truncateTitle(base.replace('_', ' ').strip());
    }

    private static String titleFromPastedText(String requested, String text) {
        if (requested != null && !requested.isBlank()) {
            return truncateTitle(requested.strip());
        }
        String firstLine = text.lines().findFirst().orElse("").strip();
        if (firstLine.isEmpty()) {
            return "Pasted agreement";
        }
        return truncateTitle(firstLine.length() > 80 ? firstLine.substring(0, 80) : firstLine);
    }

    private static String truncateTitle(String title) {
        String value = title.strip();
        if (value.isEmpty()) {
            return "Untitled agreement";
        }
        return value.length() <= MAX_TITLE_LENGTH ? value : value.substring(0, MAX_TITLE_LENGTH);
    }

}
