package com.harmoni.pos.menu.model.dto.product;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * Resolves a small set of products for recommendations or internal callers.
 */
@Data
public class ResolveProductsRequest {

    @NotNull
    private Integer storeId;

    @NotEmpty
    private List<Integer> productIds = new ArrayList<>();
}
