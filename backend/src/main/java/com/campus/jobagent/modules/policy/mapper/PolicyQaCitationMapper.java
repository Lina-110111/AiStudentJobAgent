package com.campus.jobagent.modules.policy.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.jobagent.modules.policy.entity.PolicyQaCitation;
import com.campus.jobagent.modules.policy.mapper.projection.PolicyCitationRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface PolicyQaCitationMapper extends BaseMapper<PolicyQaCitation> {

    @Select("""
            <script>
            SELECT citation.qa_record_id AS qaRecordId,
                   citation.policy_id AS policyId,
                   citation.chunk_id AS chunkId,
                   chunk_row.chunk_no AS chunkNo,
                   citation.citation_order AS citationOrder,
                   policy_row.title AS title,
                   policy_row.issuing_department AS issuingDepartment,
                   policy_row.publish_date AS publishDate,
                   policy_row.source_url AS sourceUrl,
                   chunk_row.content AS content
            FROM policy_qa_citation citation
            JOIN employment_policy policy_row ON policy_row.id = citation.policy_id
            LEFT JOIN policy_knowledge_chunk chunk_row ON chunk_row.id = citation.chunk_id
            WHERE citation.qa_record_id IN
            <foreach collection="qaRecordIds" item="qaRecordId"
                     open="(" separator="," close=")">
                #{qaRecordId}
            </foreach>
            ORDER BY citation.qa_record_id ASC, citation.citation_order ASC
            </script>
            """)
    List<PolicyCitationRow> selectByQaRecordIds(
            @Param("qaRecordIds") List<Long> qaRecordIds);
}
