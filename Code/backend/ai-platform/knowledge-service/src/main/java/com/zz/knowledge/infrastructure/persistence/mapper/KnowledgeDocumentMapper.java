package com.zz.knowledge.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zz.knowledge.infrastructure.persistence.entity.KnowledgeDocumentEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface KnowledgeDocumentMapper extends BaseMapper<KnowledgeDocumentEntity> {

    @Select("""
            SELECT id, kb_code, doc_code, doc_name, source_type, source_uri, content_text, content_hash,
                   status, version_no, ext_json, created_at, updated_at
            FROM knowledge.knowledge_document
            WHERE kb_code = #{kbCode}
              AND content_hash = #{contentHash}
            LIMIT 1
            """)
    KnowledgeDocumentEntity selectByKbCodeAndContentHash(@Param("kbCode") String kbCode,
                                                         @Param("contentHash") String contentHash);
}
