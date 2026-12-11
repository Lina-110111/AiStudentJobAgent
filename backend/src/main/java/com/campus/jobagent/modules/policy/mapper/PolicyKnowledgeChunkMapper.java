package com.campus.jobagent.modules.policy.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.jobagent.modules.policy.entity.PolicyKnowledgeChunk;
import com.campus.jobagent.modules.policy.mapper.projection.PolicyChunkSearchRow;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface PolicyKnowledgeChunkMapper extends BaseMapper<PolicyKnowledgeChunk> {

    @Delete("DELETE FROM policy_knowledge_chunk WHERE policy_id = #{policyId}")
    int purgeByPolicyId(@Param("policyId") Long policyId);

    @Select("""
            <script>
            SELECT chunk_row.id AS chunkId,
                   chunk_row.policy_id AS policyId,
                   chunk_row.chunk_no AS chunkNo,
                   chunk_row.content AS content,
                   chunk_row.keywords AS keywords,
                   policy_row.title AS title,
                   policy_row.issuing_department AS issuingDepartment,
                   policy_row.publish_date AS publishDate,
                   policy_row.source_url AS sourceUrl,
                   policy_row.data_source AS dataSource
            FROM policy_knowledge_chunk chunk_row
            JOIN employment_policy policy_row ON policy_row.id = chunk_row.policy_id
            WHERE chunk_row.deleted = 0
              AND policy_row.deleted = 0
              AND policy_row.status = 'PUBLISHED'
              AND (
                <foreach collection="terms" item="term" separator=" OR ">
                  chunk_row.content LIKE CONCAT('%', #{term}, '%')
                  OR policy_row.title LIKE CONCAT('%', #{term}, '%')
                  OR chunk_row.keywords LIKE CONCAT('%', #{term}, '%')
                </foreach>
              )
            LIMIT 60
            </script>
            """)
    List<PolicyChunkSearchRow> searchByTerms(@Param("terms") List<String> terms);
}
