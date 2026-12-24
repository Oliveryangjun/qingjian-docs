package com.teamdocs.user.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class StatusUpdateDTO {

    /** 是否启用 */
    @NotNull(message = "请指定启用状态")
    private Boolean enabled;
}