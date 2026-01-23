package com.example.core.service;
import com.baomidou.mybatisplus.extension.service.IService;
import com.example.common.result.HttpResult;
import com.example.core.dto.MemberDTO;
import com.example.core.entity.Member;
import com.github.pagehelper.PageInfo;

import java.util.List;

/**
 * 会员服务接口
 * @author yihui
 */
public interface MemberService extends IService<Member> {
    /**
     * 分页查询会员（返回 DTO）
     */
    PageInfo<MemberDTO> pageMembersWithDTO(int page, int pageSize, String keyword);

    /**
     * 新增会员
     */
    HttpResult<String> addMember(MemberDTO dto);

    /**
     * 更新会员
     */
    HttpResult<String> updateMember(MemberDTO dto);

    /**
     * 删除会员
     */
    HttpResult<String> deleteMember(Long memberId);

    /**
     * 检查用户是否为会员（带缓存）
     * @param userId 用户ID
     * @return true=是会员，false=不是会员
     */
    Boolean isUserMember(Long userId);
    /**
     * 获取所有会员的用户ID
     */
    List<Long> getAllMemberUserIds();
}