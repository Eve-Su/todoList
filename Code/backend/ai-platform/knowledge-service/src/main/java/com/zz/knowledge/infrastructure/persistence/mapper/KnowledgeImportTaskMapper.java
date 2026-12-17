package com.zz.knowledge.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zz.knowledge.infrastructure.persistence.entity.KnowledgeImportTaskEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface KnowledgeImportTaskMapper extends BaseMapper<KnowledgeImportTaskEntity> {

    @Select("""
            SELECT id, task_id, kb_code, doc_code, task_type, status, retry_count, error_message, payload_json, created_at, updated_at
            FROM knowledge.knowledge_import_task
            WHERE doc_code = #{docCode}
            ORDER BY id DESC
            LIMIT 1
            """)
    KnowledgeImportTaskEntity selectLatestByDocCode(@Param("docCode") String docCode);
}
