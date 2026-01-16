package com.example.core.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.core.entity.UserRole;
import com.example.core.mapper.UserRoleMapper;
import com.example.core.service.UserRoleService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * @author yihui
 */
@Service
@RequiredArgsConstructor
// 继承 ServiceImpl，自动实现 save/remove 等方法
public class UserRoleServiceImpl extends ServiceImpl<UserRoleMapper, UserRole>
        implements UserRoleService {

    private final UserRoleMapper userRoleMapper;

    @Override
    public List<Long> listRoleIdsByUserId(Long userId) {
        return userRoleMapper.selectList(
                        new QueryWrapper<UserRole>().eq("user_id", userId)
                ).stream()
                .map(UserRole::getRoleId)
                .collect(Collectors.toList());
    }
}
