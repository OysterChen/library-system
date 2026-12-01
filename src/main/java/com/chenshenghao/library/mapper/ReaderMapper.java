package com.chenshenghao.library.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chenshenghao.library.entity.Reader;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface ReaderMapper extends BaseMapper<Reader> {

    /**
     * 统计某读者证号的记录数，【包含已逻辑删除的】。
     *
     * 为什么不用 MP 的 count：@TableLogic 会自动拼 deleted = 0，
     * 但数据库的 uk_reader_no 唯一索引不认逻辑删除，
     * 已删除的证号依然占着索引，再用它插入会抛 DuplicateKeyException。
     */
    @Select("SELECT COUNT(*) FROM reader WHERE reader_no = #{readerNo}")
    long countByReaderNoIgnoreLogicDelete(@Param("readerNo") String readerNo);
}
