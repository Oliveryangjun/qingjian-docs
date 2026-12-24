package com.qingjian.user;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.qingjian.common.AuthContext;
import com.qingjian.common.BizException;
import com.qingjian.common.CurrentUser;
import com.qingjian.space.entity.Space;
import com.qingjian.space.entity.SpaceMember;
import com.qingjian.space.mapper.SpaceMapper;
import com.qingjian.space.mapper.SpaceMemberMapper;
import com.qingjian.user.dto.PasswordResetDTO;
import com.qingjian.user.dto.StatusUpdateDTO;
import com.qingjian.user.dto.UserCreateDTO;
import com.qingjian.user.dto.UserPermissionDTO;
import com.qingjian.user.dto.UserPermissionUpdateDTO;
import com.qingjian.user.entity.AppUser;
import com.qingjian.user.mapper.UserMapper;
import com.qingjian.user.vo.UserPermissionVO;
import com.qingjian.user.vo.UserVO;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class UserAdminServiceImpl implements UserAdminService {

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final SpaceMapper spaceMapper;
    private final SpaceMemberMapper memberMapper;

    public UserAdminServiceImpl(UserMapper userMapper, PasswordEncoder passwordEncoder,
                                SpaceMapper spaceMapper, SpaceMemberMapper memberMapper) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.spaceMapper = spaceMapper;
        this.memberMapper = memberMapper;
    }

    @Override
    public List<UserVO> listUsers() {
        requireAdmin();
        List<AppUser> users = userMapper.selectList(Wrappers.<AppUser>lambdaQuery().orderByAsc(AppUser::getId));
        Map<Long, List<UserPermissionVO>> permissionsByUser = loadPermissionsByUser();
        return users.stream().map(user -> {
            UserVO vo = toVO(user);
            vo.setPermissions(permissionsByUser.getOrDefault(user.getId(), new ArrayList<>()));
            return vo;
        }).toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserVO createUser(UserCreateDTO dto) {
        requireAdmin();
        assertUsernameAvailable(dto.getUsername());
        AppUser user = buildUser(dto);
        userMapper.insert(user);
        if (!"ADMIN".equals(user.getSystemRole())) {
            syncPermissions(user.getId(), dto.getPermissions());
        }
        UserVO vo = toVO(user);
        vo.setPermissions(loadPermissionsByUser().getOrDefault(user.getId(), new ArrayList<>()));
        return vo;
    }

    @Override
    public void updateStatus(Long userId, StatusUpdateDTO dto) {
        CurrentUser admin = requireAdmin();
        if (admin.id().equals(userId) && !dto.getEnabled()) {
            throw BizException.badRequest("不能停用当前登录账号");
        }
        AppUser user = requireUser(userId);
        user.setStatus(Boolean.TRUE.equals(dto.getEnabled()) ? 1 : 0);
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
    }

    @Override
    public void resetPassword(Long userId, PasswordResetDTO dto) {
        requireAdmin();
        AppUser user = requireUser(userId);
        user.setPasswordHash(passwordEncoder.encode(dto.getPassword()));
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updatePermissions(Long userId, UserPermissionUpdateDTO dto) {
        CurrentUser admin = requireAdmin();
        AppUser user = requireUser(userId);
        if (admin.id().equals(userId) && !"ADMIN".equals(dto.getSystemRole())) {
            throw BizException.badRequest("不能修改当前登录账号的系统角色");
        }
        user.setSystemRole(dto.getSystemRole());
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
        if ("USER".equals(dto.getSystemRole()) && dto.getPermissions() != null) {
            syncPermissions(userId, dto.getPermissions());
        }
    }

    private CurrentUser requireAdmin() {
        CurrentUser current = AuthContext.require();
        if (!current.isAdmin()) {
            throw BizException.forbidden("仅系统管理员可以执行该操作");
        }
        return current;
    }

    private void assertUsernameAvailable(String rawUsername) {
        String username = rawUsername.trim();
        Long count = userMapper.selectCount(Wrappers.<AppUser>lambdaQuery().eq(AppUser::getUsername, username));
        if (count != null && count > 0) {
            throw BizException.conflict("用户名已存在：" + username);
        }
    }

    private AppUser buildUser(UserCreateDTO dto) {
        LocalDateTime now = LocalDateTime.now();
        AppUser user = new AppUser();
        user.setUsername(dto.getUsername().trim());
        user.setDisplayName(dto.getDisplayName().trim());
        user.setPasswordHash(passwordEncoder.encode(dto.getPassword()));
        user.setSystemRole(dto.getSystemRole());
        user.setStatus(1);
        user.setCreatedAt(now);
        user.setUpdatedAt(now);
        return user;
    }

    private AppUser requireUser(Long userId) {
        AppUser user = userMapper.selectById(userId);
        if (user == null) {
            throw BizException.notFound("用户不存在");
        }
        return user;
    }

    private Map<Long, List<UserPermissionVO>> loadPermissionsByUser() {
        Map<Long, Space> spaceMap = spaceMapper.selectList(Wrappers.<Space>lambdaQuery().orderByAsc(Space::getId))
                .stream().collect(Collectors.toMap(Space::getId, Function.identity()));
        Map<Long, List<UserPermissionVO>> result = new HashMap<>();
        // 先按成员关系汇总各用户的空间角色
        memberMapper.selectList(Wrappers.<SpaceMember>lambdaQuery()).forEach(member -> {
            Space space = spaceMap.get(member.getSpaceId());
            if (space == null) return;
            String role = space.getOwnerId().equals(member.getUserId()) ? "OWNER" : member.getRole();
            result.computeIfAbsent(member.getUserId(), key -> new ArrayList<>())
                    .add(buildPermissionVO(space, role));
        });
        // 再补充缺少成员记录的空间所有者
        spaceMap.values().forEach(space -> {
            List<UserPermissionVO> list = result.computeIfAbsent(space.getOwnerId(), key -> new ArrayList<>());
            boolean exists = list.stream().anyMatch(item -> item.getSpaceId().equals(space.getId()));
            if (!exists) list.add(buildPermissionVO(space, "OWNER"));
        });
        result.values().forEach(list -> list.sort(Comparator.comparing(UserPermissionVO::getSpaceId)));
        return result;
    }

    private UserPermissionVO buildPermissionVO(Space space, String role) {
        UserPermissionVO vo = new UserPermissionVO();
        vo.setSpaceId(space.getId());
        vo.setSpaceName(space.getName());
        vo.setRole(role);
        return vo;
    }

    private void syncPermissions(Long userId, List<UserPermissionDTO> permissions) {
        if (permissions == null) return;
        Map<Long, String> desired = new LinkedHashMap<>();
        for (UserPermissionDTO permission : permissions) {
            if (permission == null || permission.getSpaceId() == null) {
                throw BizException.badRequest("空间权限配置不合法");
            }
            if (desired.containsKey(permission.getSpaceId())) {
                throw BizException.badRequest("同一空间不能重复分配权限");
            }
            if (!"EDITOR".equals(permission.getRole()) && !"VIEWER".equals(permission.getRole())) {
                throw BizException.badRequest("空间角色仅支持编辑者或只读成员");
            }
            desired.put(permission.getSpaceId(), permission.getRole());
        }
        Map<Long, Space> spaceMap = spaceMapper.selectList(Wrappers.<Space>lambdaQuery())
                .stream().collect(Collectors.toMap(Space::getId, Function.identity()));
        for (Long spaceId : desired.keySet()) {
            if (!spaceMap.containsKey(spaceId)) {
                throw BizException.notFound("空间不存在：" + spaceId);
            }
        }
        List<SpaceMember> existing = memberMapper.selectList(Wrappers.<SpaceMember>lambdaQuery()
                .eq(SpaceMember::getUserId, userId));
        Map<Long, SpaceMember> existingBySpace = existing.stream()
                .collect(Collectors.toMap(SpaceMember::getSpaceId, Function.identity(), (first, second) -> first));
        // 覆盖调整非所有者成员关系：未勾选则移除，角色变化则更新
        for (SpaceMember member : existing) {
            Space space = spaceMap.get(member.getSpaceId());
            if (space == null || space.getOwnerId().equals(userId)) continue;
            String targetRole = desired.get(member.getSpaceId());
            if (targetRole == null) {
                memberMapper.deleteById(member.getId());
            } else if (!targetRole.equals(member.getRole())) {
                member.setRole(targetRole);
                memberMapper.updateById(member);
            }
        }
        // 新勾选的空间补充成员关系
        for (Map.Entry<Long, String> entry : desired.entrySet()) {
            Space space = spaceMap.get(entry.getKey());
            if (space.getOwnerId().equals(userId) || existingBySpace.containsKey(space.getId())) continue;
            SpaceMember member = new SpaceMember();
            member.setSpaceId(space.getId());
            member.setUserId(userId);
            member.setRole(entry.getValue());
            member.setCreatedAt(LocalDateTime.now());
            memberMapper.insert(member);
        }
    }

    private UserVO toVO(AppUser user) {
        UserVO vo = new UserVO();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setDisplayName(user.getDisplayName());
        vo.setSystemRole(user.getSystemRole());
        vo.setEnabled(user.getStatus() != null && user.getStatus() == 1);
        vo.setCreatedAt(user.getCreatedAt());
        return vo;
    }
}