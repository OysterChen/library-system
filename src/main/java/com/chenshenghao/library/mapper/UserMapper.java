package com.chenshenghao.library.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chenshenghao.library.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface UserMapper extends BaseMapper<User> {

    /**
     * 按登录账号查，【包含已逻辑删除的】。
     *
     * 和 reader.uk_reader_no 一样的坑：sys_user.uk_username 唯一索引不认 deleted，
     * 已删除的账号依然占着位置。删了读者又重新加同证号的读者时，
     * 必须先把这条历史账号"复活"，否则 INSERT 直接抛 DuplicateKeyException。
     */
    @Select("SELECT * FROM sys_user WHERE username = #{username} LIMIT 1")
    User selectByUsernameIgnoreLogicDelete(@Param("username") String username);

    /**
     * 按关联的读者 id 查账号，【包含已逻辑删除的】。
     * 读者改证号时要用它定位到原账号，避免新建出第二条账号。
     */
    @Select("SELECT * FROM sys_user WHERE reader_id = #{readerId} LIMIT 1")
    User selectByReaderIdIgnoreLogicDelete(@Param("readerId") Long readerId);

    /**
     * 覆盖写一条账号并把它重置为可用状态。
     *
     * 不能用 MP 的 updateById：@TableLogic 会自动拼上 deleted = 0，
     * 而 deleted = 1 的历史账号正是我们要复活的那条，条件永远不成立。
     */
    @Update("""
            UPDATE sys_user
               SET username = #{username},
                   password = #{password},
                   role = #{role},
                   reader_id = #{readerId},
                   name = #{name},
                   status = #{status},
                   deleted = 0
             WHERE id = #{id}
            """)
    int overwriteAccount(User user);

    /**
     * 读者被删除时，连带把它的登录账号置为已删除，否则账号还能登进来。
     */
    @Update("UPDATE sys_user SET deleted = 1 WHERE reader_id = #{readerId} AND deleted = 0")
    int removeByReaderId(@Param("readerId") Long readerId);
}
