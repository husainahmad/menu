package com.harmoni.pos.menu.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;
import lombok.experimental.Accessors;

import java.util.Date;

/**
 * Entity representing a Table (dining table) in a store.
 */
@Data
@Accessors(chain = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class Table {

    /**
     * The table is free and can be seated.
     */
    public static final String STATUS_AVAILABLE = "AVAILABLE";

    /**
     * Guests are seated and have an active order.
     */
    public static final String STATUS_OCCUPIED = "OCCUPIED";

    /**
     * The table is pre-booked for a future guest.
     */
    public static final String STATUS_RESERVED = "RESERVED";

    /**
     * The guests are done ordering and are waiting to pay.
     */
    public static final String STATUS_BILL_REQUESTED = "BILL_REQUESTED";

    /**
     * The unique identifier of the table.
     */
    private Integer id;

    /**
     * The store ID associated with the table.
     */
    private Integer storeId;

    /**
     * The store entity associated with the table.
     */
    private Store store;

    /**
     * The floor ID the table stands on.
     */
    private Integer floorId;

    /**
     * The floor entity the table stands on.
     */
    private Floor floor;

    /**
     * The name of the table.
     */
    private String name;

    /**
     * The seating capacity of the table.
     */
    private Integer capacity;

    /**
     * Floor-plan shape: SQUARE, ROUND or RECTANGLE.
     */
    private String shape;

    /**
     * Horizontal position on the floor plan, as a percentage of the canvas.
     */
    private Integer posX;

    /**
     * Vertical position on the floor plan, as a percentage of the canvas.
     */
    private Integer posY;

    /**
     * Width on the floor plan, as a percentage of the canvas.
     */
    private Integer width;

    /**
     * Height on the floor plan, as a percentage of the canvas.
     */
    private Integer height;

    /**
     * Whether the table is active at the cashier.
     */
    private Boolean active;

    /**
     * Lifecycle status: AVAILABLE, OCCUPIED, RESERVED or BILL_REQUESTED.
     */
    private String status;

    /**
     * When the table was seated or reserved, cleared when it becomes available.
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss")
    private Date openedAt;

    /**
     * How many guests are seated or expected at the table.
     */
    private Integer guestCount;

    /**
     * The creation timestamp of the table.
     */
    private Date createdAt;

    /**
     * The last update timestamp of the table.
     */
    private Date updatedAt;

    /**
     * The deletion timestamp of the table.
     */
    private Date deletedAt;

}