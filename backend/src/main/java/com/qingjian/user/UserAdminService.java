package com.qingjian.user;

import com.qingjian.user.dto.PasswordResetDTO;
import com.qingjian.user.dto.StatusUpdateDTO;
import com.qingjian.user.dto.UserCreateDTO;
import com.qingjian.user.dto.UserPermissionUpdateDTO;
import com.qingjian.user.vo.UserVO;

import java.util.List;

public interface UserAdminService {

    /** 查询全部系统用户。 */
    List<UserVO> listUsers();

    /** 创建用户。 */
    UserVO createUser(UserCreateDTO dto);

    /** 启用或停用用户。 */
    void updateStatus(Long userId, StatusUpdateDTO dto);

    /** 重置用户密码。 */
    void resetPassword(Long userId, PasswordResetDTO dto);

    /** 调整用户系统角色与空间权限。 */
    void updatePermissions(Long userId, UserPermissionUpdateDTO dto);
}