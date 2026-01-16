package com.example.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.auth.entity.Permission;
import org.apache.ibatis.annotations.Mapper;

/**
 * @author yihui
 */
@Mapper
public interface PermissionMapper extends BaseMapper<Permission> {
}