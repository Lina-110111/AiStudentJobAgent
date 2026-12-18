package com.campus.jobagent.modules.dict.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.jobagent.modules.dict.entity.DictItem;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface DictItemMapper extends BaseMapper<DictItem> {

    @Select("""
            <script>
            SELECT *
            FROM sys_dict_item
            WHERE dict_code = #{dictCode}
              AND deleted = 0
              <if test="!includeDisabled">
                AND status = 1
              </if>
            ORDER BY sort_no, id
            </script>
            """)
    List<DictItem> selectByDictCode(
            @Param("dictCode") String dictCode,
            @Param("includeDisabled") boolean includeDisabled);

    @Select("""
            SELECT COUNT(*)
            FROM sys_dict_item
            WHERE dict_code = #{dictCode}
              AND item_value = #{itemValue}
              AND deleted = 0
            """)
    int countByValue(
            @Param("dictCode") String dictCode,
            @Param("itemValue") String itemValue);

    @Delete("DELETE FROM sys_dict_item WHERE id = #{id}")
    int deletePhysical(@Param("id") Long id);
}
