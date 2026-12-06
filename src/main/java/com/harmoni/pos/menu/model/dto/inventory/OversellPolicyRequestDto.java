package com.harmoni.pos.menu.model.dto.inventory;

import com.harmoni.pos.menu.model.OversellPolicy;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * Store-level default for selling exhausted tracked stock.
 */
@Data
public class OversellPolicyRequestDto {

    @NotNull
    private Integer storeId;

    @NotNull
    private OversellPolicy policy;
}
