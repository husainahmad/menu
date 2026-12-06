package com.harmoni.pos.menu.model;

/**
 * Why a stock quantity changed. Every change writes one movement row.
 */
public enum StockMovementType {
    RECEIPT,
    WASTE,
    CORRECTION,
    SALE,
    VOID,
    RELEASE,
    EXPIRED,
    RESTOCK,
    OVERSELL
}
