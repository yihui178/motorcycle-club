package com.example.core.service.impl;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.core.entity.User;
import com.example.core.mapper.UserMapper;
import com.example.core.service.UserService;
import org.springframework.stereotype.Service;
/**
 * 用户服务实现类（core-service 只读）
 */
@Service
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {
}
