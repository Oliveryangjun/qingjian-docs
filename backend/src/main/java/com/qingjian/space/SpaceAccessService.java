package com.qingjian.space;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.qingjian.common.BizException;
import com.qingjian.common.CurrentUser;
import com.qingjian.space.entity.Space;
import com.qingjian.space.entity.SpaceMember;
import com.qingjian.space.mapper.SpaceMapper;
import com.qingjian.space.mapper.SpaceMemberMapper;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class SpaceAccessService {

    private static final Map<String, Integer> ROLE_RANK = Map.of("VIEWER", 1, "EDITOR", 2, "OWNER", 3);

    private final SpaceMapper spaceMapper;
    private final SpaceMemberMapper memberMapper;

    public SpaceAccessService(SpaceMapper spaceMapper, SpaceMemberMapper memberMapper) {
        this.spaceMapper = spaceMapper;
        this.memberMapper = memberMapper;
    }

    /** 读取空间，不存在时抛 404。 */
    public Space requireSpace(Long spaceId) {
        Space space = spaceMapper.selectById(spaceId);
        if (space == null) {
            throw BizException.notFound("空间不存在或已被删除");
        }
        return space;
    }

    /** 返回当前用户的空间角色，系统管理员视为 OWNER。 */
    public String requireMember(Long spaceId, CurrentUser user) {
        Space space = requireSpace(spaceId);
        if (user.isAdmin()) {
            return "OWNER";
        }
        SpaceMember member = memberMapper.selectOne(Wrappers.<SpaceMember>lambdaQuery()
                .eq(SpaceMember::getSpaceId, space.getId())
                .eq(SpaceMember::getUserId, user.id()));
        if (member == null) {
            throw BizException.forbidden("无权访问该空间");
        }
        return member.getRole();
    }

    /** 要求可写角色（OWNER / EDITOR）。 */
    public String requireEditor(Long spaceId, CurrentUser user) {
        String role = requireMember(spaceId, user);
        if (rank(role) < rank("EDITOR")) {
            throw BizException.forbidden("当前为只读成员，无法执行该操作");
        }
        return role;
    }

    /** 要求空间所有者或系统管理员。 */
    public void requireOwner(Long spaceId, CurrentUser user) {
        String role = requireMember(spaceId, user);
        if (!"OWNER".equals(role)) {
            throw BizException.forbidden("仅空间所有者可以执行该操作");
        }
    }

    public boolean canEdit(String role) {
        return rank(role) >= rank("EDITOR");
    }

    private int rank(String role) {
        return ROLE_RANK.getOrDefault(role, 0);
    }
}