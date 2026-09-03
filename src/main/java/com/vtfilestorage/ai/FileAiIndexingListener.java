package com.vtfilestorage.ai;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class FileAiIndexingListener {

    private final FileAiIndexingService indexingService;

    public FileAiIndexingListener(FileAiIndexingService indexingService) {
        this.indexingService = indexingService;
    }

    @Async("aiIndexTaskExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onFileUploaded(FileUploadedEvent event) {
        indexingService.indexFile(event.fileId());
    }
}
