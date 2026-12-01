package com.chenshenghao.library.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chenshenghao.library.entity.User;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface UserMapper extends BaseMapper<User> {
}
