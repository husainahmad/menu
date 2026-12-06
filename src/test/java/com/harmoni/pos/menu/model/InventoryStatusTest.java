package com.harmoni.pos.menu.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

class InventoryStatusTest {

    @Test
    void untrackedItemIsAlwaysUntracked() {
        assertEquals(InventoryStatus.UNTRACKED,
                InventoryStatus.resolve(false, false, BigDecimal.ZERO, BigDecimal.TEN));
    }

    @Test
    void emptyStockIsBlockedOrBackordered() {
        assertEquals(InventoryStatus.OUT_OF_STOCK,
                InventoryStatus.resolve(true, false, BigDecimal.ZERO, BigDecimal.TEN));
        assertEquals(InventoryStatus.BACKORDER,
                InventoryStatus.resolve(true, true, BigDecimal.ZERO, BigDecimal.TEN));
    }

    @Test
    void lowStockOnlyAppliesWhenAReorderLevelIsSet() {
        assertEquals(InventoryStatus.LOW_STOCK,
                InventoryStatus.resolve(true, false, new BigDecimal("5"), new BigDecimal("10")));
        assertEquals(InventoryStatus.OK,
                InventoryStatus.resolve(true, false, new BigDecimal("5"), BigDecimal.ZERO));
        assertEquals(InventoryStatus.OK,
                InventoryStatus.resolve(true, false, new BigDecimal("11"), new BigDecimal("10")));
    }
}
