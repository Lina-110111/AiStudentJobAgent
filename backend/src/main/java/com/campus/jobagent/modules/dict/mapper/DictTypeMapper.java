package com.campus.jobagent.modules.dict.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.jobagent.modules.dict.entity.DictType;
import com.campus.jobagent.modules.dict.mapper.projection.DictTypeRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface DictTypeMapper extends BaseMapper<DictType> {

    @Select("""
            SELECT *
            FROM sys_dict_type
            WHERE dict_code = #{dictCode}
              AND deleted = 0
            LIMIT 1
            """)
    DictType selectByCode(@Param("dictCode") String dictCode);

    @Select("""
            <script>
            SELECT dict_row.id,
                   dict_row.dict_code,
                   dict_row.dict_name,
                   dict_row.description,
                   dict_row.status,
                   COUNT(item_row.id) AS item_count
            FROM sys_dict_type dict_row
            LEFT JOIN sys_dict_item item_row
              ON item_row.dict_code = dict_row.dict_code
             AND item_row.deleted = 0
            WHERE dict_row.deleted = 0
              <if test="keyword != null and keyword != ''">
                AND (dict_row.dict_code LIKE CONCAT('%', #{keyword}, '%')
                     OR dict_row.dict_name LIKE CONCAT('%', #{keyword}, '%'))
              </if>
              <if test="status != null">
                AND dict_row.status = #{status}
              </if>
            GROUP BY dict_row.id, dict_row.dict_code, dict_row.dict_name,
                     dict_row.description, dict_row.status
            ORDER BY dict_row.id DESC
            </script>
            """)
    IPage<DictTypeRow> selectTypePage(
            Page<DictTypeRow> page,
            @Param("keyword") String keyword,
            @Param("status") Integer status);
}
