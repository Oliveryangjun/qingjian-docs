package com.qingjian.space;

import com.qingjian.space.dto.MemberAddDTO;
import com.qingjian.space.dto.MemberRoleDTO;
import com.qingjian.space.dto.SpaceSaveDTO;
import com.qingjian.space.vo.MemberVO;
import com.qingjian.space.vo.SpaceVO;

import java.util.List;

public interface SpaceService {

    /** 当前用户可访问的空间列表。 */
    List<SpaceVO> listMySpaces();

    /** 新建空间，当前用户成为所有者。 */
    SpaceVO createSpace(SpaceSaveDTO dto);

    /** 查询空间详情。 */
    SpaceVO getSpace(Long spaceId);

    /** 修改空间名称与简介。 */
    SpaceVO updateSpace(Long spaceId, SpaceSaveDTO dto);

    /** 删除空间及其全部文档、评论和附件。 */
    void deleteSpace(Long spaceId);

    /** 查询空间成员。 */
    List<MemberVO> listMembers(Long spaceId);

    /** 按用户名添加成员。 */
    MemberVO addMember(Long spaceId, MemberAddDTO dto);

    /** 修改成员角色。 */
    void updateMemberRole(Long spaceId, Long memberId, MemberRoleDTO dto);

    /** 移除成员。 */
    void removeMember(Long spaceId, Long memberId);
}