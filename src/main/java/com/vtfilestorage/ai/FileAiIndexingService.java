package com.vtfilestorage.ai;

import com.vtfilestorage.storage.FileNotFoundException;
import com.vtfilestorage.storage.ObjectStorageService;
import com.vtfilestorage.storage.StoredFile;
import com.vtfilestorage.storage.StoredFileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.time.Instant;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class FileAiIndexingService {

    private final AiProperties properties;
    private final StoredFileRepository fileRepository;
    private final FileAiIndexRepository indexRepository;
    private final ObjectStorageService objectStorageService;
    private final DocumentTextExtractor textExtractor;
    private final DocumentAnalyzer documentAnalyzer;

    public FileAiIndexingService(
            AiProperties properties,
            StoredFileRepository fileRepository,
            FileAiIndexRepository indexRepository,
            ObjectStorageService objectStorageService,
            DocumentTextExtractor textExtractor,
            DocumentAnalyzer documentAnalyzer
    ) {
        this.properties = properties;
        this.fileRepository = fileRepository;
        this.indexRepository = indexRepository;
        this.objectStorageService = objectStorageService;
        this.textExtractor = textExtractor;
        this.documentAnalyzer = documentAnalyzer;
    }

    @Transactional
    public void indexFile(UUID fileId) {
        StoredFile file = fileRepository.findById(fileId)
                .orElseThrow(() -> new FileNotFoundException("File not found."));
        Instant now = Instant.now();
        FileAiIndex index = indexRepository.findById(fileId)
                .orElseGet(() -> new FileAiIndex(file.getId(), file.getOwnerId(), now));

        if (!properties.enabled()) {
            index.markSkipped("AI indexing is disabled.", now);
            indexRepository.save(index);
            return;
        }

        try (InputStream content = objectStorageService.get(file.getBucketName(), file.getObjectKey())) {
            var extracted = textExtractor.extract(file, content);
            if (extracted.isEmpty()) {
                index.markSkipped("Text extraction is only enabled for text-like files.", now);
                indexRepository.save(index);
                return;
            }

            DocumentAnalysis analysis = documentAnalyzer.analyze(extracted.get());
            index.markIndexed(
                    extracted.get(),
                    analysis.summary(),
                    encodeTags(analysis.tags()),
                    encodeVector(analysis.embedding()),
                    Instant.now()
            );
            indexRepository.save(index);
        } catch (Exception e) {
            index.markFailed(limit(e.getMessage()), Instant.now());
            indexRepository.save(index);
        }
    }

    @Transactional(readOnly = true)
    public FileInsightResponse insight(UUID ownerId, UUID fileId) {
        StoredFile file = fileRepository.findByIdAndOwnerId(fileId, ownerId)
                .orElseThrow(() -> new FileNotFoundException("File not found."));

        return indexRepository.findByFileIdAndOwnerId(fileId, ownerId)
                .map(index -> FileInsightResponse.from(file, index))
                .orElseGet(() -> FileInsightResponse.pending(file));
    }

    @Transactional(readOnly = true)
    public List<FileSearchResultResponse> search(UUID ownerId, String query, int limit) {
        if (query == null || query.isBlank()) {
            return List.of();
        }

        double[] queryEmbedding = documentAnalyzer.embed(query);
        return indexRepository.findByOwnerIdAndStatus(ownerId, FileAiIndexStatus.INDEXED).stream()
                .map(index -> toSearchResult(ownerId, index, queryEmbedding))
                .flatMap(List::stream)
                .sorted(Comparator.comparingDouble(FileSearchResultResponse::score).reversed())
                .limit(Math.max(1, Math.min(limit, 25)))
                .toList();
    }

    private List<FileSearchResultResponse> toSearchResult(UUID ownerId, FileAiIndex index, double[] queryEmbedding) {
        return fileRepository.findByIdAndOwnerId(index.getFileId(), ownerId)
                .map(file -> List.of(new FileSearchResultResponse(
                        file.getId(),
                        file.getOriginalFilename(),
                        index.getSummary(),
                        decodeTags(index.getTags()),
                        cosine(queryEmbedding, decodeVector(index.getEmbedding()))
                )))
                .orElseGet(List::of);
    }

    static String encodeTags(List<String> tags) {
        return String.join(",", tags);
    }

    static List<String> decodeTags(String tags) {
        if (tags == null || tags.isBlank()) {
            return List.of();
        }
        return Arrays.stream(tags.split(","))
                .map(String::trim)
                .filter(tag -> !tag.isEmpty())
                .toList();
    }

    static String encodeVector(double[] vector) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < vector.length; i++) {
            if (i > 0) {
                builder.append(',');
            }
            builder.append(String.format(Locale.ROOT, "%.6f", vector[i]));
        }
        return builder.toString();
    }

    static double[] decodeVector(String encoded) {
        if (encoded == null || encoded.isBlank()) {
            return new double[0];
        }
        String[] parts = encoded.split(",");
        double[] vector = new double[parts.length];
        for (int i = 0; i < parts.length; i++) {
            vector[i] = Double.parseDouble(parts[i]);
        }
        return vector;
    }

    private double cosine(double[] left, double[] right) {
        int length = Math.min(left.length, right.length);
        double score = 0.0;
        for (int i = 0; i < length; i++) {
            score += left[i] * right[i];
        }
        return Math.round(score * 10_000.0) / 10_000.0;
    }

    private String limit(String message) {
        if (message == null || message.isBlank()) {
            return "AI indexing failed.";
        }
        return message.length() <= 1000 ? message : message.substring(0, 1000);
    }
}
