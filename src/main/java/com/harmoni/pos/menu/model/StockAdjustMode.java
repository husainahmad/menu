package com.harmoni.pos.menu.model;

/**
 * How a manual stock adjustment interprets its quantity.
 */
public enum StockAdjustMode {
    /** Add received stock. */
    RECEIVE,
    /** Remove wasted or damaged stock. */
    WASTE,
    /** Apply a signed correction delta. */
    CORRECTION,
    /** Set the absolute on-hand count. */
    SET
}
