package com.harmoni.pos.menu.model;

/**
 * Lifecycle of a stock reservation.
 */
public enum ReservationStatus {
    RESERVED,
    COMMITTED,
    RELEASED,
    EXPIRED,
    RESTOCKED
}
