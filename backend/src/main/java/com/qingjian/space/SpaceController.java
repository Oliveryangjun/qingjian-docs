package com.qingjian.space;

import com.qingjian.common.ApiResponse;
import com.qingjian.space.dto.MemberAddDTO;
import com.qingjian.space.dto.MemberRoleDTO;
import com.qingjian.space.dto.SpaceSaveDTO;
import com.qingjian.space.vo.MemberVO;
import com.qingjian.space.vo.SpaceVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/spaces")
public class SpaceController {

    private final SpaceService spaceService;

    public SpaceController(SpaceService spaceService) {
        this.spaceService = spaceService;
    }

    @GetMapping
    public ApiResponse<List<SpaceVO>> list() {
        return ApiResponse.ok(spaceService.listMySpaces());
    }

    @PostMapping
    public ApiResponse<SpaceVO> create(@Valid @RequestBody SpaceSaveDTO dto) {
        return ApiResponse.ok(spaceService.createSpace(dto));
    }

    @GetMapping("/{id}")
    public ApiResponse<SpaceVO> detail(@PathVariable Long id) {
        return ApiResponse.ok(spaceService.getSpace(id));
    }

    @PutMapping("/{id}")
    public ApiResponse<SpaceVO> update(@PathVariable Long id, @Valid @RequestBody SpaceSaveDTO dto) {
        return ApiResponse.ok(spaceService.updateSpace(id, dto));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        spaceService.deleteSpace(id);
        return ApiResponse.ok();
    }

    @GetMapping("/{id}/members")
    public ApiResponse<List<MemberVO>> members(@PathVariable Long id) {
        return ApiResponse.ok(spaceService.listMembers(id));
    }

    @PostMapping("/{id}/members")
    public ApiResponse<MemberVO> addMember(@PathVariable Long id, @Valid @RequestBody MemberAddDTO dto) {
        return ApiResponse.ok(spaceService.addMember(id, dto));
    }

    @PutMapping("/{id}/members/{memberId}")
    public ApiResponse<Void> updateMember(@PathVariable Long id, @PathVariable Long memberId,
                                          @Valid @RequestBody MemberRoleDTO dto) {
        spaceService.updateMemberRole(id, memberId, dto);
        return ApiResponse.ok();
    }

    @DeleteMapping("/{id}/members/{memberId}")
    public ApiResponse<Void> removeMember(@PathVariable Long id, @PathVariable Long memberId) {
        spaceService.removeMember(id, memberId);
        return ApiResponse.ok();
    }
}