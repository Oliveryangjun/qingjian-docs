package com.qingjian.user.vo;

import lombok.Data;

@Data
public class UserPermissionVO {

    /** 空间主键 */
    private Long spaceId;
    /** 空间名称 */
    private String spaceName;
    /** 空间角色：OWNER / EDITOR / VIEWER */
    private String role;
}