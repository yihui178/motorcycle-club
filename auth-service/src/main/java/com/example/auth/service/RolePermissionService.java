package com.example.auth.service;

import java.util.List;

/**
 * @author yihui
 */
public interface RolePermissionService {
    List<Long> listPermissionIdsByRoleIds(List<Long> roleIds);
}
