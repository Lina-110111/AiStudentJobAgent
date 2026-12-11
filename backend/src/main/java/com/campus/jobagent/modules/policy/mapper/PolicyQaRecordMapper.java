package com.campus.jobagent.modules.policy.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.jobagent.modules.policy.entity.PolicyQaRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface PolicyQaRecordMapper extends BaseMapper<PolicyQaRecord> {

    @Select("""
            SELECT *
            FROM policy_qa_record
            WHERE user_id = #{userId}
              AND conversation_id = #{conversationId}
              AND deleted = 0
            ORDER BY id DESC
            LIMIT #{limit}
            """)
    List<PolicyQaRecord> selectRecentByConversation(
            @Param("userId") Long userId,
            @Param("conversationId") String conversationId,
            @Param("limit") int limit);
}
