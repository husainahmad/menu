package com.harmoni.pos.business.service.table;

import com.harmoni.pos.business.service.floor.FloorService;
import com.harmoni.pos.business.service.store.StoreService;
import com.harmoni.pos.exception.BusinessBadRequestException;
import com.harmoni.pos.menu.mapper.TableMapper;
import com.harmoni.pos.menu.model.Table;
import com.harmoni.pos.menu.model.dto.TableStatusDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TableServiceImplTest {

    @Mock
    private TableMapper tableMapper;

    @Mock
    private StoreService storeService;

    @Mock
    private FloorService floorService;

    @InjectMocks
    private TableServiceImpl tableService;

    private Table table;

    @BeforeEach
    void setUp() {
        table = new Table()
                .setId(1)
                .setName("T1")
                .setStatus(Table.STATUS_AVAILABLE)
                .setGuestCount(0);
    }

    private TableStatusDto statusDto(String status) {
        TableStatusDto dto = new TableStatusDto();
        dto.setStatus(status);
        return dto;
    }

    @Test
    void seatAvailableTable_shouldBecomeOccupied() {
        when(tableMapper.selectByPrimaryKey(1)).thenReturn(table);
        when(tableMapper.updateStatus(any(Table.class))).thenReturn(1);

        TableStatusDto dto = statusDto("occupied");
        dto.setGuestCount(4);
        Table updated = tableService.updateStatus(1, dto);

        assertEquals(Table.STATUS_OCCUPIED, updated.getStatus());
        assertNotNull(updated.getOpenedAt());
        assertEquals(4, updated.getGuestCount());
        verify(tableMapper).updateStatus(table);
    }

    @Test
    void markOccupiedAsBillRequested_shouldKeepOpenedAt() {
        table.setStatus(Table.STATUS_OCCUPIED);
        table.setOpenedAt(new java.util.Date());
        when(tableMapper.selectByPrimaryKey(1)).thenReturn(table);
        when(tableMapper.updateStatus(any(Table.class))).thenReturn(1);

        Table updated = tableService.updateStatus(1, statusDto("BILL_REQUESTED"));

        assertEquals(Table.STATUS_BILL_REQUESTED, updated.getStatus());
        assertNotNull(updated.getOpenedAt());
    }

    @Test
    void clearBillRequested_shouldReleaseTable() {
        table.setStatus(Table.STATUS_BILL_REQUESTED);
        table.setOpenedAt(new java.util.Date());
        table.setGuestCount(3);
        when(tableMapper.selectByPrimaryKey(1)).thenReturn(table);
        when(tableMapper.updateStatus(any(Table.class))).thenReturn(1);

        Table updated = tableService.updateStatus(1, statusDto("AVAILABLE"));

        assertEquals(Table.STATUS_AVAILABLE, updated.getStatus());
        assertNull(updated.getOpenedAt());
        assertEquals(0, updated.getGuestCount());
    }

    @Test
    void checkoutReserved_shouldBecomeOccupied() {
        table.setStatus(Table.STATUS_RESERVED);
        table.setOpenedAt(new java.util.Date());
        when(tableMapper.selectByPrimaryKey(1)).thenReturn(table);
        when(tableMapper.updateStatus(any(Table.class))).thenReturn(1);

        Table updated = tableService.updateStatus(1, statusDto("OCCUPIED"));

        assertEquals(Table.STATUS_OCCUPIED, updated.getStatus());
        assertNotNull(updated.getOpenedAt());
    }

    @Test
    void invalidTransition_shouldThrow() {
        when(tableMapper.selectByPrimaryKey(1)).thenReturn(table);

        assertThrows(BusinessBadRequestException.class,
                () -> tableService.updateStatus(1, statusDto("BILL_REQUESTED")));
        verify(tableMapper, never()).updateStatus(any(Table.class));
    }

    @Test
    void invalidStatus_shouldThrow() {
        when(tableMapper.selectByPrimaryKey(1)).thenReturn(table);

        assertThrows(BusinessBadRequestException.class,
                () -> tableService.updateStatus(1, statusDto("SLEEPING")));
    }

    @Test
    void sameStatusWithoutGuestChange_shouldNotWrite() {
        when(tableMapper.selectByPrimaryKey(1)).thenReturn(table);

        Table updated = tableService.updateStatus(1, statusDto("AVAILABLE"));

        assertEquals(Table.STATUS_AVAILABLE, updated.getStatus());
        verify(tableMapper, never()).updateStatus(any(Table.class));
    }
}
