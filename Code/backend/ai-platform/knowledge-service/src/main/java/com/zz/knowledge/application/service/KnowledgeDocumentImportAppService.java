package com.zz.knowledge.application.service;

import java.time.LocalDateTime;
import java.util.UUID;

import com.zz.knowledge.api.dto.document.KnowledgeDocumentImportRequest;
import com.zz.knowledge.api.dto.document.KnowledgeDocumentImportResponse;
import com.zz.knowledge.infrastructure.persistence.entity.KnowledgeDocumentEntity;
import com.zz.knowledge.infrastructure.persistence.entity.KnowledgeImportTaskEntity;
import com.zz.knowledge.infrastructure.persistence.mapper.KnowledgeDocumentMapper;
import com.zz.knowledge.infrastructure.persistence.mapper.KnowledgeImportTaskMapper;
import com.zz.knowledge.infrastructure.persistence.repository.KnowledgeChunkRepository;
import com.zz.knowledge.util.KnowledgeContentHashUtil;
import com.zz.platform.common.util.JsonUtil;
import com.zz.platform.common.util.TraceUtil;
import com.zz.platform.mq.constant.MqTagConstant;
import com.zz.platform.mq.constant.MqTopicConstant;
import com.zz.platform.mq.message.BaseMqMessage;
import com.zz.platform.mq.producer.RocketMqProducer;
import org.springframework.stereotype.Service;

@Service
public class KnowledgeDocumentImportAppService {

    private final KnowledgeDocumentMapper knowledgeDocumentMapper;
    private final KnowledgeImportTaskMapper knowledgeImportTaskMapper;
    private final KnowledgeChunkRepository knowledgeChunkRepository;
    private final RocketMqProducer rocketMqProducer;

    public KnowledgeDocumentImportAppService(KnowledgeDocumentMapper knowledgeDocumentMapper,
                                             KnowledgeImportTaskMapper knowledgeImportTaskMapper,
                                             KnowledgeChunkRepository knowledgeChunkRepository,
                                             RocketMqProducer rocketMqProducer) {
        this.knowledgeDocumentMapper = knowledgeDocumentMapper;
        this.knowledgeImportTaskMapper = knowledgeImportTaskMapper;
        this.knowledgeChunkRepository = knowledgeChunkRepository;
        this.rocketMqProducer = rocketMqProducer;
    }

    public KnowledgeDocumentImportResponse importDocument(KnowledgeDocumentImportRequest request) {
        String normalizedContent = KnowledgeContentHashUtil.normalize(request.getContentText());
        String contentHash = KnowledgeContentHashUtil.sha256(normalizedContent);
        KnowledgeDocumentEntity existedDocument = knowledgeDocumentMapper
                .selectByKbCodeAndContentHash(request.getKbCode(), contentHash);
        if (existedDocument != null) {
            return handleExistingDocumentImport(existedDocument, request.getKbCode(), normalizedContent);
        }

        return createNewImport(request, normalizedContent, contentHash);
    }

    private KnowledgeDocumentImportResponse handleExistingDocumentImport(KnowledgeDocumentEntity existedDocument,
                                                                        String kbCode,
                                                                        String normalizedContent) {
        long chunkCount = knowledgeChunkRepository.countByDocumentId(existedDocument.getId());
        KnowledgeImportTaskEntity latestTask = knowledgeImportTaskMapper.selectLatestByDocCode(existedDocument.getDocCode());

        if (isReadyDocument(existedDocument, chunkCount)) {
            return KnowledgeDocumentImportResponse.builder()
                    .taskId(null)
                    .docCode(existedDocument.getDocCode())
                    .status("EXISTED")
                    .build();
        }

        if (isImportingDocument(existedDocument, latestTask)) {
            return KnowledgeDocumentImportResponse.builder()
                    .taskId(latestTask == null ? null : latestTask.getTaskId())
                    .docCode(existedDocument.getDocCode())
                    .status("IMPORTING")
                    .build();
        }

        return retryImport(existedDocument, kbCode, normalizedContent);
    }

    private KnowledgeDocumentImportResponse createNewImport(KnowledgeDocumentImportRequest request,
                                                            String normalizedContent,
                                                            String contentHash) {

        String docCode = UUID.randomUUID().toString().replace("-", "");
        String taskId = UUID.randomUUID().toString().replace("-", "");
        LocalDateTime now = LocalDateTime.now();

        KnowledgeDocumentEntity document = new KnowledgeDocumentEntity();
        document.setKbCode(request.getKbCode());
        document.setDocCode(docCode);
        document.setDocName(request.getDocName());
        document.setSourceType(request.getSourceType());
        document.setSourceUri(request.getSourceUri());
        document.setContentText(normalizedContent);
        document.setContentHash(contentHash);
        document.setStatus("IMPORTING");
        document.setVersionNo(1);
        document.setCreatedAt(now);
        document.setUpdatedAt(now);
        knowledgeDocumentMapper.insert(document);

        KnowledgeImportTaskEntity task = new KnowledgeImportTaskEntity();
        task.setTaskId(taskId);
        task.setKbCode(request.getKbCode());
        task.setDocCode(docCode);
        task.setTaskType(MqTagConstant.DOC_IMPORT);
        task.setStatus("PENDING");
        task.setRetryCount(0);
        task.setPayloadJson(JsonUtil.toJson(new ImportPayload(document.getId(), request.getKbCode(), normalizedContent)));
        task.setCreatedAt(now);
        task.setUpdatedAt(now);
        knowledgeImportTaskMapper.insert(task);

        rocketMqProducer.syncSend(MqTopicConstant.AI_KNOWLEDGE_IMPORT_TOPIC, BaseMqMessage.builder()
                .taskId(taskId)
                .taskType(MqTagConstant.DOC_IMPORT)
                .traceId(TraceUtil.currentTraceId())
                .businessId(docCode)
                .sourceService("knowledge-service")
                .payloadJson(task.getPayloadJson())
                .timestamp(System.currentTimeMillis())
                .build());

        return KnowledgeDocumentImportResponse.builder()
                .taskId(taskId)
                .docCode(docCode)
                .status("IMPORTING")
                .build();
    }

    private KnowledgeDocumentImportResponse retryImport(KnowledgeDocumentEntity existedDocument,
                                                        String kbCode,
                                                        String normalizedContent) {
        knowledgeChunkRepository.deleteByDocumentId(existedDocument.getId());

        LocalDateTime now = LocalDateTime.now();
        existedDocument.setStatus("IMPORTING");
        existedDocument.setUpdatedAt(now);
        knowledgeDocumentMapper.updateById(existedDocument);

        String taskId = UUID.randomUUID().toString().replace("-", "");
        KnowledgeImportTaskEntity task = new KnowledgeImportTaskEntity();
        task.setTaskId(taskId);
        task.setKbCode(kbCode);
        task.setDocCode(existedDocument.getDocCode());
        task.setTaskType(MqTagConstant.DOC_IMPORT);
        task.setStatus("PENDING");
        task.setRetryCount(0);
        task.setPayloadJson(JsonUtil.toJson(new ImportPayload(existedDocument.getId(), kbCode, normalizedContent)));
        task.setCreatedAt(now);
        task.setUpdatedAt(now);
        knowledgeImportTaskMapper.insert(task);

        rocketMqProducer.syncSend(MqTopicConstant.AI_KNOWLEDGE_IMPORT_TOPIC, BaseMqMessage.builder()
                .taskId(taskId)
                .taskType(MqTagConstant.DOC_IMPORT)
                .traceId(TraceUtil.currentTraceId())
                .businessId(existedDocument.getDocCode())
                .sourceService("knowledge-service")
                .payloadJson(task.getPayloadJson())
                .timestamp(System.currentTimeMillis())
                .build());

        return KnowledgeDocumentImportResponse.builder()
                .taskId(taskId)
                .docCode(existedDocument.getDocCode())
                .status("RETRYING")
                .build();
    }

    private boolean isReadyDocument(KnowledgeDocumentEntity document, long chunkCount) {
        return "READY".equalsIgnoreCase(document.getStatus()) && chunkCount > 0;
    }

    private boolean isImportingDocument(KnowledgeDocumentEntity document, KnowledgeImportTaskEntity latestTask) {
        if (!"IMPORTING".equalsIgnoreCase(document.getStatus())) {
            return false;
        }
        if (latestTask == null || latestTask.getStatus() == null) {
            return false;
        }
        return "PENDING".equalsIgnoreCase(latestTask.getStatus())
                || "IMPORTING".equalsIgnoreCase(latestTask.getStatus());
    }

    private record ImportPayload(Long documentId, String kbCode, String contentText) {
    }
}
