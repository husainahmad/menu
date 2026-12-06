package com.harmoni.pos.menu.model;

import java.math.BigDecimal;

/**
 * The stock state shown for one inventory row.
 */
public enum InventoryStatus {
    /** No stock row, or tracking disabled: always sellable. */
    UNTRACKED,
    /** Tracked with enough stock and above the reorder level. */
    OK,
    /** Tracked and at or below its reorder level. */
    LOW_STOCK,
    /** Tracked and empty, with the store/item blocking backorders. */
    OUT_OF_STOCK,
    /** Tracked and empty, but backorders are allowed. */
    BACKORDER;

    /**
     * Resolves the status from the effective stock values.
     *
     * @param tracked        whether the item is tracked at this store
     * @param allowBackorder whether an exhausted item may still be sold
     * @param available      quantity still available, may be {@code null}
     * @param reorderLevel   low-stock threshold, may be {@code null}
     * @return the status
     */
    public static InventoryStatus resolve(boolean tracked, boolean allowBackorder,
                                          BigDecimal available, BigDecimal reorderLevel) {
        if (!tracked) {
            return UNTRACKED;
        }
        BigDecimal stock = available == null ? BigDecimal.ZERO : available;
        if (stock.signum() <= 0) {
            return allowBackorder ? BACKORDER : OUT_OF_STOCK;
        }
        BigDecimal reorder = reorderLevel == null ? BigDecimal.ZERO : reorderLevel;
        return reorder.signum() > 0 && stock.compareTo(reorder) <= 0 ? LOW_STOCK : OK;
    }
}
