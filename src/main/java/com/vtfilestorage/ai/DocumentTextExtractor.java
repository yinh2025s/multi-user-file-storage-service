package com.vtfilestorage.ai;

import com.vtfilestorage.storage.StoredFile;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;

@Component
public class DocumentTextExtractor {

    private final AiProperties properties;

    public DocumentTextExtractor(AiProperties properties) {
        this.properties = properties;
    }

    public Optional<String> extract(StoredFile file, InputStream inputStream) throws IOException {
        if (!isTextLike(file)) {
            return Optional.empty();
        }

        int maxBytes = properties.maxTextChars() * 4;
        ByteArrayOutputStream output = new ByteArrayOutputStream(Math.min(maxBytes, 8192));
        byte[] buffer = new byte[4096];
        int remaining = maxBytes;
        int read;
        while (remaining > 0 && (read = inputStream.read(buffer, 0, Math.min(buffer.length, remaining))) != -1) {
            output.write(buffer, 0, read);
            remaining -= read;
        }

        String text = output.toString(StandardCharsets.UTF_8);
        if (text.length() > properties.maxTextChars()) {
            text = text.substring(0, properties.maxTextChars());
        }
        return text.isBlank() ? Optional.empty() : Optional.of(text);
    }

    private boolean isTextLike(StoredFile file) {
        String contentType = file.getContentType().toLowerCase(Locale.ROOT);
        String filename = file.getOriginalFilename().toLowerCase(Locale.ROOT);

        return contentType.startsWith("text/")
                || contentType.equals("application/json")
                || contentType.equals("application/xml")
                || contentType.equals("application/csv")
                || filename.endsWith(".txt")
                || filename.endsWith(".md")
                || filename.endsWith(".csv")
                || filename.endsWith(".json")
                || filename.endsWith(".xml");
    }
}
