package com.harmoni.pos.business.service.inventory;

import com.harmoni.pos.exception.BusinessBadRequestException;
import com.harmoni.pos.menu.mapper.InventoryMapper;
import com.harmoni.pos.menu.model.InventoryItemType;
import com.harmoni.pos.menu.model.InventoryStock;
import com.harmoni.pos.menu.model.ReservationStatus;
import com.harmoni.pos.menu.model.StockMovement;
import com.harmoni.pos.menu.model.StockMovementType;
import com.harmoni.pos.menu.model.StockReservation;
import com.harmoni.pos.menu.model.dto.inventory.ReservationItemDto;
import com.harmoni.pos.menu.model.dto.inventory.ReservationRequestDto;
import com.harmoni.pos.menu.model.dto.inventory.ReservationResponseDto;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InventoryServiceImplTest {

    @Mock
    private InventoryMapper inventoryMapper;

    @InjectMocks
    private InventoryServiceImpl inventoryService;

    @Test
    void reserve_onUntrackedItem_doesNothing() {
        ReservationRequestDto request = request("SKU", 10, "2");
        when(inventoryMapper.selectStock(7, InventoryItemType.SKU, 10)).thenReturn(null);

        ReservationResponseDto response = inventoryService.reserve(request, "cashier");

        assertTrue(response.isReserved());
        assertTrue(response.getBackordered().isEmpty());
        verify(inventoryMapper, never()).insertReservation(any());
    }

    @Test
    void reserve_whenBlockedAndEmpty_throws() {
        ReservationRequestDto request = request("SKU", 10, "2");
        InventoryStock stock = stock(5L, "0", "0");
        when(inventoryMapper.selectStock(7, InventoryItemType.SKU, 10)).thenReturn(stock);
        when(inventoryMapper.selectOversellPolicy(7)).thenReturn("BLOCK");

        assertThrows(BusinessBadRequestException.class,
                () -> inventoryService.reserve(request, "cashier"));
        verify(inventoryMapper, never()).insertReservation(any());
    }

    @Test
    void reserve_whenAllowedAndEmpty_marksBackorder() {
        ReservationRequestDto request = request("SKU", 10, "2");
        InventoryStock stock = stock(5L, "0", "0");
        when(inventoryMapper.selectStock(7, InventoryItemType.SKU, 10)).thenReturn(stock);
        when(inventoryMapper.selectOversellPolicy(7)).thenReturn("ALLOW");

        ReservationResponseDto response = inventoryService.reserve(request, "cashier");

        assertTrue(response.isReserved());
        assertEquals(1, response.getBackordered().size());
        ArgumentCaptor<StockReservation> captor = ArgumentCaptor.forClass(StockReservation.class);
        verify(inventoryMapper).insertReservation(captor.capture());
        assertTrue(captor.getValue().getBackorder());
    }

    @Test
    void commit_reserved_writesSaleMovementAndMarksCommitted() {
        StockReservation reservation = reservation(ReservationStatus.RESERVED, "2");
        when(inventoryMapper.selectByOrder("ORD-1")).thenReturn(List.of(reservation));
        InventoryStock before = stock(5L, "10", "2");
        InventoryStock after = stock(5L, "8", "0");
        when(inventoryMapper.selectStock(7, InventoryItemType.SKU, 10))
                .thenReturn(before)
                .thenReturn(after);
        when(inventoryMapper.commitReserved(5L, new BigDecimal("2"))).thenReturn(1);

        inventoryService.commit("ORD-1", "cashier");

        ArgumentCaptor<StockMovement> movement = ArgumentCaptor.forClass(StockMovement.class);
        verify(inventoryMapper).insertMovement(movement.capture());
        assertEquals(StockMovementType.SALE, movement.getValue().getMovementType());
        assertEquals(0, new BigDecimal("-2").compareTo(movement.getValue().getQuantityDelta()));
        verify(inventoryMapper).updateReservationStatus(1L, ReservationStatus.COMMITTED);
    }

    @Test
    void release_committedRestocksAndMarksRestocked() {
        StockReservation reservation = reservation(ReservationStatus.COMMITTED, "2");
        when(inventoryMapper.selectByOrder("ORD-1")).thenReturn(List.of(reservation));
        InventoryStock before = stock(5L, "8", "0");
        InventoryStock after = stock(5L, "10", "0");
        when(inventoryMapper.selectStock(7, InventoryItemType.SKU, 10))
                .thenReturn(before)
                .thenReturn(after);

        inventoryService.release("ORD-1", null, "cashier");

        verify(inventoryMapper).restock(5L, new BigDecimal("2"));
        ArgumentCaptor<StockMovement> movement = ArgumentCaptor.forClass(StockMovement.class);
        verify(inventoryMapper).insertMovement(movement.capture());
        assertEquals(StockMovementType.VOID, movement.getValue().getMovementType());
        verify(inventoryMapper).updateReservationStatus(1L, ReservationStatus.RESTOCKED);
    }

    @Test
    void release_reservedOnlyReleasesTheHold() {
        StockReservation reservation = reservation(ReservationStatus.RESERVED, "2");
        when(inventoryMapper.selectByOrder("ORD-1")).thenReturn(List.of(reservation));
        when(inventoryMapper.selectStock(7, InventoryItemType.SKU, 10)).thenReturn(stock(5L, "10", "2"));

        inventoryService.release("ORD-1", null, "cashier");

        verify(inventoryMapper).releaseReserved(5L, new BigDecimal("2"));
        verify(inventoryMapper, never()).restock(any(), any());
    }

    private static ReservationRequestDto request(String type, int id, String quantity) {
        ReservationItemDto item = new ReservationItemDto();
        item.setItemType(InventoryItemType.valueOf(type));
        item.setItemId(id);
        item.setQuantity(new BigDecimal(quantity));
        ReservationRequestDto request = new ReservationRequestDto();
        request.setOrderNo("ORD-1");
        request.setBatchNo(0);
        request.setStoreId(7);
        request.setItems(List.of(item));
        return request;
    }

    private static InventoryStock stock(Long id, String quantity, String reserved) {
        return new InventoryStock()
                .setId(id)
                .setStoreId(7)
                .setItemType(InventoryItemType.SKU)
                .setItemId(10)
                .setTracked(true)
                .setQuantity(new BigDecimal(quantity))
                .setReservedQuantity(new BigDecimal(reserved))
                .setReorderLevel(BigDecimal.ZERO);
    }

    private static StockReservation reservation(ReservationStatus status, String quantity) {
        return new StockReservation()
                .setId(1L)
                .setOrderNo("ORD-1")
                .setBatchNo(0)
                .setStoreId(7)
                .setItemType(InventoryItemType.SKU)
                .setItemId(10)
                .setQuantity(new BigDecimal(quantity))
                .setStatus(status)
                .setBackorder(false);
    }
}
