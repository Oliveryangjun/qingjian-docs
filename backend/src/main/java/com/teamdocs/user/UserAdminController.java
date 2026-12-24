package com.teamdocs.user;

import com.teamdocs.common.ApiResponse;
import com.teamdocs.user.dto.PasswordResetDTO;
import com.teamdocs.user.dto.StatusUpdateDTO;
import com.teamdocs.user.dto.UserCreateDTO;
import com.teamdocs.user.dto.UserPermissionUpdateDTO;
import com.teamdocs.user.vo.UserVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/users")
public class UserAdminController {

    private final UserAdminService userAdminService;

    public UserAdminController(UserAdminService userAdminService) {
        this.userAdminService = userAdminService;
    }

    @GetMapping
    public ApiResponse<List<UserVO>> list() {
        return ApiResponse.ok(userAdminService.listUsers());
    }

    @PostMapping
    public ApiResponse<UserVO> create(@Valid @RequestBody UserCreateDTO dto) {
        return ApiResponse.ok(userAdminService.createUser(dto));
    }

    @PutMapping("/{id}/status")
    public ApiResponse<Void> updateStatus(@PathVariable Long id, @Valid @RequestBody StatusUpdateDTO dto) {
        userAdminService.updateStatus(id, dto);
        return ApiResponse.ok();
    }

    @PutMapping("/{id}/password")
    public ApiResponse<Void> resetPassword(@PathVariable Long id, @Valid @RequestBody PasswordResetDTO dto) {
        userAdminService.resetPassword(id, dto);
        return ApiResponse.ok();
    }

    @PutMapping("/{id}/permissions")
    public ApiResponse<Void> updatePermissions(@PathVariable Long id, @Valid @RequestBody UserPermissionUpdateDTO dto) {
        userAdminService.updatePermissions(id, dto);
        return ApiResponse.ok();
    }
}