package com.example.core.mapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.core.entity.User;
import org.apache.ibatis.annotations.Mapper;
/**
 * 用户 Mapper（core-service 只读）
 */
@Mapper
public interface UserMapper extends BaseMapper<User> {
}