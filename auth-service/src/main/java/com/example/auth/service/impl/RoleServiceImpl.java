package com.example.auth.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.auth.entity.Role;
import com.example.auth.mapper.RoleMapper;
import com.example.auth.service.RoleService;
import org.springframework.stereotype.Service;

/**
 * @author yihui
 */
@Service  // 这里使用 @Service 注解让 Spring 管理此类
public class RoleServiceImpl extends ServiceImpl<RoleMapper, Role> implements RoleService {
}
