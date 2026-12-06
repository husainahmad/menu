package com.harmoni.pos.menu.mapper;

import com.harmoni.pos.menu.model.InventoryItemType;
import com.harmoni.pos.menu.model.InventoryItemView;
import com.harmoni.pos.menu.model.InventoryStock;
import com.harmoni.pos.menu.model.OversellPolicy;
import com.harmoni.pos.menu.model.ReservationStatus;
import com.harmoni.pos.menu.model.StockMovement;
import com.harmoni.pos.menu.model.StockReservation;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.util.List;

/**
 * Persistence for inventory stock, reservations and the movement ledger.
 */
@Mapper
public interface InventoryMapper {

    InventoryStock selectStock(@Param("storeId") Integer storeId,
                               @Param("itemType") InventoryItemType itemType,
                               @Param("itemId") Integer itemId);

    List<InventoryStock> selectStocks(@Param("storeId") Integer storeId,
                                      @Param("itemType") InventoryItemType itemType,
                                      @Param("ids") List<Integer> ids);

    String selectOversellPolicy(@Param("storeId") Integer storeId);

    int updateOversellPolicy(@Param("storeId") Integer storeId,
                             @Param("policy") OversellPolicy policy);

    int upsertStock(@Param("stock") InventoryStock stock);

    int applyDelta(@Param("id") Long id,
                   @Param("delta") BigDecimal delta,
                   @Param("updatedBy") String updatedBy);

    int setQuantity(@Param("id") Long id,
                    @Param("quantity") BigDecimal quantity,
                    @Param("updatedBy") String updatedBy);

    int reserveIfAvailable(@Param("id") Long id, @Param("quantity") BigDecimal quantity);

    int reserveUnconditionally(@Param("id") Long id, @Param("quantity") BigDecimal quantity);

    int releaseReserved(@Param("id") Long id, @Param("quantity") BigDecimal quantity);

    int commitReserved(@Param("id") Long id, @Param("quantity") BigDecimal quantity);

    int restock(@Param("id") Long id, @Param("quantity") BigDecimal quantity);

    StockReservation selectReservation(@Param("orderNo") String orderNo,
                                       @Param("batchNo") Integer batchNo,
                                       @Param("itemType") InventoryItemType itemType,
                                       @Param("itemId") Integer itemId);

    List<StockReservation> selectByOrder(@Param("orderNo") String orderNo);

    List<StockReservation> selectByOrderAndBatch(@Param("orderNo") String orderNo,
                                                 @Param("batchNo") Integer batchNo);

    int insertReservation(@Param("reservation") StockReservation reservation);

    int updateReservationStatus(@Param("id") Long id,
                                @Param("status") ReservationStatus status);

    int insertMovement(@Param("movement") StockMovement movement);

    List<StockMovement> selectMovements(@Param("storeId") Integer storeId,
                                        @Param("itemType") InventoryItemType itemType,
                                        @Param("itemId") Integer itemId,
                                        @Param("limit") Integer limit);

    List<InventoryItemView> selectSkuInventory(@Param("storeId") Integer storeId);

    List<InventoryItemView> selectOptionInventory(@Param("storeId") Integer storeId);

    List<InventoryItemView> selectInventoryPage(@Param("storeId") Integer storeId,
                                                @Param("itemType") InventoryItemType itemType,
                                                @Param("search") String search,
                                                @Param("status") String status,
                                                @Param("policyAllow") boolean policyAllow,
                                                @Param("afterType") String afterType,
                                                @Param("afterId") Integer afterId,
                                                @Param("limit") int limit);
}
