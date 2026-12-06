package com.harmoni.pos.business.service.inventory;

import com.harmoni.pos.exception.BusinessBadRequestException;
import com.harmoni.pos.menu.mapper.InventoryMapper;
import com.harmoni.pos.menu.model.InventoryItemType;
import com.harmoni.pos.menu.model.InventoryItemView;
import com.harmoni.pos.menu.model.InventoryStatus;
import com.harmoni.pos.menu.model.InventoryStock;
import com.harmoni.pos.menu.model.OversellPolicy;
import com.harmoni.pos.menu.model.ReservationStatus;
import com.harmoni.pos.menu.model.StockAdjustMode;
import com.harmoni.pos.menu.model.StockMovement;
import com.harmoni.pos.menu.model.StockMovementType;
import com.harmoni.pos.menu.model.StockReservation;
import com.harmoni.pos.menu.model.dto.inventory.AdjustStockRequestDto;
import com.harmoni.pos.menu.model.dto.inventory.InventoryItemDto;
import com.harmoni.pos.menu.model.dto.inventory.InventoryListResponseDto;
import com.harmoni.pos.menu.model.dto.inventory.OversellPolicyRequestDto;
import com.harmoni.pos.menu.model.dto.inventory.ReservationItemDto;
import com.harmoni.pos.menu.model.dto.inventory.ReservationRequestDto;
import com.harmoni.pos.menu.model.dto.inventory.ReservationResponseDto;
import com.harmoni.pos.menu.model.dto.inventory.UpdateTrackingRequestDto;
import com.harmoni.pos.menu.model.dto.validation.CustomizationGroupSelectionDto;
import com.harmoni.pos.menu.model.dto.validation.CustomizationOptionSelectionDto;
import com.harmoni.pos.menu.model.dto.validation.ValidateOrderItemRequest;
import com.harmoni.pos.menu.model.dto.validation.ValidateOrderItemsRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Inventory application service.
 *
 * <p>Stock changes are conditional SQL updates, so two concurrent sales cannot
 * reserve the same unit. Reservations are idempotent by order/batch/item, which
 * is what makes retries after a timeout safe.</p>
 */
@RequiredArgsConstructor
@Service("inventoryService")
@Slf4j
public class InventoryServiceImpl implements InventoryService {

    private static final int DEFAULT_MOVEMENT_LIMIT = 100;
    private static final int MAX_MOVEMENT_LIMIT = 500;
    private static final int DEFAULT_PAGE_SIZE = 50;
    private static final int MAX_PAGE_SIZE = 200;

    private final InventoryMapper inventoryMapper;

    @Override
    public InventoryListResponseDto list(Integer storeId, InventoryItemType itemType,
                                         String search, String status, String afterType,
                                         Integer afterId, Integer limit) {
        int size = limit == null || limit <= 0
                ? DEFAULT_PAGE_SIZE : Math.min(limit, MAX_PAGE_SIZE);
        String policy = oversellPolicy(storeId);
        String cursorType = afterType == null || afterType.isBlank() || afterId == null
                ? null : afterType;
        Integer cursorId = cursorType == null ? null : afterId;

        List<InventoryItemView> rows = inventoryMapper.selectInventoryPage(
                storeId, itemType, search, status,
                OversellPolicy.ALLOW.name().equals(policy),
                cursorType, cursorId, size + 1);

        boolean hasMore = rows.size() > size;
        List<InventoryItemView> page = hasMore ? rows.subList(0, size) : rows;
        List<InventoryItemDto> items = page.stream()
                .map(view -> toDto(view, policy))
                .toList();

        InventoryListResponseDto response = new InventoryListResponseDto();
        response.setStoreId(storeId);
        response.setOversellPolicy(policy);
        response.setItems(new ArrayList<>(items));
        response.setHasMore(hasMore);
        if (hasMore && !page.isEmpty()) {
            InventoryItemView last = page.get(page.size() - 1);
            response.setNextCursor(last.getItemType() + ":" + last.getItemId());
        }
        return response;
    }

    @Override
    public List<StockMovement> movements(Integer storeId, InventoryItemType itemType,
                                         Integer itemId, Integer limit) {
        int size = limit == null || limit <= 0
                ? DEFAULT_MOVEMENT_LIMIT : Math.min(limit, MAX_MOVEMENT_LIMIT);
        return inventoryMapper.selectMovements(storeId, itemType, itemId, size);
    }

    @Override
    @Transactional(transactionManager = "menuSQLTransactionManager")
    public StockMovement adjust(AdjustStockRequestDto request, String username) {
        InventoryStock stock = requireStock(request.getStoreId(), request.getItemType(),
                request.getItemId());
        BigDecimal oldQuantity = value(stock.getQuantity());
        BigDecimal newQuantity = switch (request.getMode()) {
            case RECEIVE -> oldQuantity.add(request.getQuantity().abs());
            case WASTE -> oldQuantity.subtract(request.getQuantity().abs());
            case CORRECTION -> oldQuantity.add(request.getQuantity());
            case SET -> request.getQuantity();
        };
        if (newQuantity.signum() < 0) {
            throw new BusinessBadRequestException("exception.inventory.quantity.negative", null);
        }
        BigDecimal reserved = value(stock.getReservedQuantity());
        if (newQuantity.compareTo(reserved) < 0 && !effectiveAllowBackorder(stock)) {
            throw new BusinessBadRequestException("exception.inventory.quantity.belowReserved",
                    new Object[]{newQuantity.toPlainString(), reserved.toPlainString()});
        }

        inventoryMapper.setQuantity(stock.getId(), newQuantity, username);
        InventoryStock updated = inventoryMapper.selectStock(request.getStoreId(),
                request.getItemType(), request.getItemId());
        StockMovement movement = new StockMovement()
                .setStoreId(request.getStoreId())
                .setItemType(request.getItemType())
                .setItemId(request.getItemId())
                .setMovementType(movementType(request.getMode(), newQuantity.subtract(oldQuantity)))
                .setQuantityDelta(newQuantity.subtract(oldQuantity))
                .setQuantityAfter(value(updated.getQuantity()))
                .setReason(request.getReason())
                .setNote(request.getNote())
                .setCreatedBy(username);
        inventoryMapper.insertMovement(movement);
        return movement;
    }

    @Override
    @Transactional(transactionManager = "menuSQLTransactionManager")
    public void updateTracking(UpdateTrackingRequestDto request, String username) {
        InventoryStock existing = inventoryMapper.selectStock(request.getStoreId(),
                request.getItemType(), request.getItemId());

        BigDecimal quantity = firstNonNull(request.getQuantity(),
                existing == null ? null : existing.getQuantity(), BigDecimal.ZERO);
        BigDecimal reserved = existing == null
                ? BigDecimal.ZERO : value(existing.getReservedQuantity());
        BigDecimal reorder = firstNonNull(request.getReorderLevel(),
                existing == null ? null : existing.getReorderLevel(), BigDecimal.ZERO);
        Boolean allowBackorder = firstNonNull(request.getAllowBackorder(),
                existing == null ? null : existing.getAllowBackorder(), null);

        boolean allow = allowBackorder != null
                ? allowBackorder
                : storeAllowsOversell(request.getStoreId());
        requireQuantityAtLeastReserved(quantity, reserved, allow);

        inventoryMapper.upsertStock(new InventoryStock()
                .setStoreId(request.getStoreId())
                .setItemType(request.getItemType())
                .setItemId(request.getItemId())
                .setTracked(request.getTracked())
                .setQuantity(quantity)
                .setReservedQuantity(reserved)
                .setReorderLevel(reorder)
                .setAllowBackorder(allowBackorder)
                .setUpdatedBy(username));

        recordTrackingMovement(existing, request, quantity, username);
    }

    private void recordTrackingMovement(InventoryStock existing, UpdateTrackingRequestDto request,
                                        BigDecimal quantity, String username) {
        BigDecimal oldQuantity = existing == null ? BigDecimal.ZERO : value(existing.getQuantity());
        if (quantity.compareTo(oldQuantity) == 0) {
            return;
        }
        inventoryMapper.insertMovement(new StockMovement()
                .setStoreId(request.getStoreId())
                .setItemType(request.getItemType())
                .setItemId(request.getItemId())
                .setMovementType(quantity.compareTo(oldQuantity) > 0
                        ? StockMovementType.RECEIPT : StockMovementType.CORRECTION)
                .setQuantityDelta(quantity.subtract(oldQuantity))
                .setQuantityAfter(quantity)
                .setReason("TRACKING")
                .setCreatedBy(username));
    }

    private static void requireQuantityAtLeastReserved(BigDecimal quantity, BigDecimal reserved,
                                                       boolean allowBackorder) {
        if (quantity.compareTo(reserved) < 0 && !allowBackorder) {
            throw new BusinessBadRequestException("exception.inventory.quantity.belowReserved",
                    new Object[]{quantity.toPlainString(), reserved.toPlainString()});
        }
    }

    private boolean storeAllowsOversell(Integer storeId) {
        return OversellPolicy.ALLOW.name().equals(oversellPolicy(storeId));
    }

    private static <T> T firstNonNull(T first, T second, T fallback) {
        if (first != null) {
            return first;
        }
        return second != null ? second : fallback;
    }

    @Override
    public void updateOversellPolicy(OversellPolicyRequestDto request) {
        if (inventoryMapper.updateOversellPolicy(request.getStoreId(), request.getPolicy()) == 0) {
            throw new BusinessBadRequestException("exception.store.id.notFound", null);
        }
    }

    @Override
    @Transactional(transactionManager = "menuSQLTransactionManager")
    public ReservationResponseDto reserve(ReservationRequestDto request, String username) {
        String policy = oversellPolicy(request.getStoreId());
        int batchNo = request.getBatchNo() == null ? 0 : request.getBatchNo();
        List<ReservationItemDto> backordered = new ArrayList<>();

        for (ReservationItemDto item : request.getItems()) {
            requirePositiveQuantity(item);
            InventoryStock stock = trackedStock(request.getStoreId(), item);
            if (stock == null || alreadyReserved(request.getOrderNo(), batchNo, item)) {
                continue;
            }
            boolean allowBackorder = effectiveAllowBackorder(stock, policy);
            boolean backorder = reserveStock(stock, item, allowBackorder);
            insertReservation(request.getOrderNo(), batchNo, request.getStoreId(), item, backorder);
            if (backorder) {
                backordered.add(item);
            }
        }

        ReservationResponseDto response = new ReservationResponseDto();
        response.setReserved(true);
        response.setBackordered(backordered);
        return response;
    }

    private static void requirePositiveQuantity(ReservationItemDto item) {
        if (item.getQuantity() == null || item.getQuantity().signum() <= 0) {
            throw new BusinessBadRequestException("exception.inventory.quantity.invalid", null);
        }
    }

    private InventoryStock trackedStock(Integer storeId, ReservationItemDto item) {
        InventoryStock stock = inventoryMapper.selectStock(storeId, item.getItemType(), item.getItemId());
        return stock == null || !Boolean.TRUE.equals(stock.getTracked()) ? null : stock;
    }

    private boolean alreadyReserved(String orderNo, int batchNo, ReservationItemDto item) {
        StockReservation existing = inventoryMapper.selectReservation(orderNo, batchNo,
                item.getItemType(), item.getItemId());
        if (existing == null) {
            return false;
        }
        if (existing.getQuantity().compareTo(item.getQuantity()) != 0) {
            throw new BusinessBadRequestException("exception.inventory.reservation.conflict",
                    new Object[]{orderNo, item.getItemType(), item.getItemId()});
        }
        return true;
    }

    /**
     * Reserves one stock row. Returns {@code true} when the reservation went past
     * the available quantity and is therefore a backorder.
     */
    private boolean reserveStock(InventoryStock stock, ReservationItemDto item, boolean allowBackorder) {
        if (inventoryMapper.reserveIfAvailable(stock.getId(), item.getQuantity()) > 0) {
            return false;
        }
        InventoryStock latest = inventoryMapper.selectStock(stock.getStoreId(),
                item.getItemType(), item.getItemId());
        BigDecimal available = latest == null ? BigDecimal.ZERO : latest.availableQuantity();
        if (available.compareTo(item.getQuantity()) >= 0
                && inventoryMapper.reserveIfAvailable(stock.getId(), item.getQuantity()) > 0) {
            return false;
        }
        if (!allowBackorder) {
            throw insufficient(item, available);
        }
        inventoryMapper.reserveUnconditionally(stock.getId(), item.getQuantity());
        return true;
    }

    private void insertReservation(String orderNo, int batchNo, Integer storeId,
                                   ReservationItemDto item, boolean backorder) {
        inventoryMapper.insertReservation(new StockReservation()
                .setOrderNo(orderNo)
                .setBatchNo(batchNo)
                .setStoreId(storeId)
                .setItemType(item.getItemType())
                .setItemId(item.getItemId())
                .setQuantity(item.getQuantity())
                .setStatus(ReservationStatus.RESERVED)
                .setBackorder(backorder));
    }

    @Override
    public ReservationResponseDto reserveForValidation(ValidateOrderItemsRequest request,
                                                       String username) {
        ReservationRequestDto reservation = new ReservationRequestDto();
        reservation.setOrderNo(request.getOrderNo());
        reservation.setBatchNo(request.getBatchNo() == null ? 0 : request.getBatchNo());
        reservation.setStoreId(request.getStoreId());
        reservation.setItems(toReservationItems(request));
        return reserve(reservation, username);
    }

    /**
     * Flattens the basket with collectors: each SKU contributes one entry, each
     * option contributes its quantity multiplied by the line quantity, and
     * duplicate item keys are summed.
     */
    private static List<ReservationItemDto> toReservationItems(ValidateOrderItemsRequest request) {
        Map<InventoryItemKey, BigDecimal> quantities = request.getItems().stream()
                .flatMap(InventoryServiceImpl::reservationEntries)
                .collect(Collectors.groupingBy(
                        InventoryReservationEntry::key,
                        LinkedHashMap::new,
                        Collectors.reducing(BigDecimal.ZERO,
                                InventoryReservationEntry::quantity, BigDecimal::add)));

        return quantities.entrySet().stream()
                .map(entry -> toReservationItem(entry.getKey(), entry.getValue()))
                .filter(Objects::nonNull)
                .toList();
    }

    private static Stream<InventoryReservationEntry> reservationEntries(ValidateOrderItemRequest line) {
        if (line == null) {
            return Stream.empty();
        }
        int lineQuantity = line.getQuantity() == null ? 0 : line.getQuantity();
        Stream<InventoryReservationEntry> sku = Stream.of(new InventoryReservationEntry(
                new InventoryItemKey(InventoryItemType.SKU, line.getSkuId()),
                BigDecimal.valueOf(lineQuantity)));
        Stream<InventoryReservationEntry> options = line.getCustomizations() == null
                ? Stream.empty()
                : line.getCustomizations().stream()
                        .filter(Objects::nonNull)
                        .flatMap(group -> group.getOptions() == null
                                ? Stream.empty() : group.getOptions().stream())
                        .filter(Objects::nonNull)
                        .map(option -> new InventoryReservationEntry(
                                new InventoryItemKey(InventoryItemType.CUSTOMIZATION_OPTION,
                                        option.getCustomizationOptionId()),
                                BigDecimal.valueOf((long) (option.getQuantity() == null
                                        ? 0 : option.getQuantity()) * lineQuantity)));
        return Stream.concat(sku, options);
    }

    private static ReservationItemDto toReservationItem(InventoryItemKey key, BigDecimal quantity) {
        if (key.itemId() == null || quantity == null || quantity.signum() <= 0) {
            return null;
        }
        ReservationItemDto item = new ReservationItemDto();
        item.setItemType(key.itemType());
        item.setItemId(key.itemId());
        item.setQuantity(quantity);
        return item;
    }

    private record InventoryReservationEntry(InventoryItemKey key, BigDecimal quantity) {
    }

    private record InventoryItemKey(InventoryItemType itemType, Integer itemId) {
    }

    @Override
    @Transactional(transactionManager = "menuSQLTransactionManager")
    public void commit(String orderNo, String username) {
        for (StockReservation reservation : inventoryMapper.selectByOrder(orderNo)) {
            if (reservation.getStatus() != ReservationStatus.RESERVED) {
                continue;
            }
            InventoryStock stock = inventoryMapper.selectStock(reservation.getStoreId(),
                    reservation.getItemType(), reservation.getItemId());
            if (stock == null) {
                inventoryMapper.updateReservationStatus(reservation.getId(),
                        ReservationStatus.COMMITTED);
                continue;
            }
            if (inventoryMapper.commitReserved(stock.getId(), reservation.getQuantity()) == 0) {
                continue;
            }
            InventoryStock updated = inventoryMapper.selectStock(reservation.getStoreId(),
                    reservation.getItemType(), reservation.getItemId());
            inventoryMapper.insertMovement(new StockMovement()
                    .setStoreId(reservation.getStoreId())
                    .setItemType(reservation.getItemType())
                    .setItemId(reservation.getItemId())
                    .setMovementType(Boolean.TRUE.equals(reservation.getBackorder())
                            ? StockMovementType.OVERSELL : StockMovementType.SALE)
                    .setQuantityDelta(reservation.getQuantity().negate())
                    .setQuantityAfter(value(updated.getQuantity()))
                    .setReferenceType("ORDER")
                    .setReferenceId(orderNo)
                    .setCreatedBy(username));
            inventoryMapper.updateReservationStatus(reservation.getId(),
                    ReservationStatus.COMMITTED);
        }
    }

    @Override
    @Transactional(transactionManager = "menuSQLTransactionManager")
    public void release(String orderNo, Integer batchNo, String username) {
        List<StockReservation> reservations = batchNo == null
                ? inventoryMapper.selectByOrder(orderNo)
                : inventoryMapper.selectByOrderAndBatch(orderNo, batchNo);
        for (StockReservation reservation : reservations) {
            InventoryStock stock = inventoryMapper.selectStock(reservation.getStoreId(),
                    reservation.getItemType(), reservation.getItemId());
            if (stock == null) {
                inventoryMapper.updateReservationStatus(reservation.getId(),
                        ReservationStatus.RELEASED);
                continue;
            }
            if (reservation.getStatus() == ReservationStatus.RESERVED) {
                inventoryMapper.releaseReserved(stock.getId(), reservation.getQuantity());
                inventoryMapper.updateReservationStatus(reservation.getId(),
                        ReservationStatus.RELEASED);
            } else if (reservation.getStatus() == ReservationStatus.COMMITTED) {
                inventoryMapper.restock(stock.getId(), reservation.getQuantity());
                InventoryStock updated = inventoryMapper.selectStock(reservation.getStoreId(),
                        reservation.getItemType(), reservation.getItemId());
                inventoryMapper.insertMovement(new StockMovement()
                        .setStoreId(reservation.getStoreId())
                        .setItemType(reservation.getItemType())
                        .setItemId(reservation.getItemId())
                        .setMovementType(StockMovementType.VOID)
                        .setQuantityDelta(reservation.getQuantity())
                        .setQuantityAfter(value(updated.getQuantity()))
                        .setReferenceType("ORDER")
                        .setReferenceId(orderNo)
                        .setCreatedBy(username));
                inventoryMapper.updateReservationStatus(reservation.getId(),
                        ReservationStatus.RESTOCKED);
            }
        }
    }

    private InventoryStock requireStock(Integer storeId, InventoryItemType itemType, Integer itemId) {
        InventoryStock stock = inventoryMapper.selectStock(storeId, itemType, itemId);
        if (stock == null) {
            throw new BusinessBadRequestException("exception.inventory.item.notTracked", null);
        }
        return stock;
    }

    private InventoryItemDto toDto(InventoryItemView view, String policy) {
        boolean tracked = Boolean.TRUE.equals(view.getTracked());
        BigDecimal quantity = value(view.getQuantity());
        BigDecimal reserved = value(view.getReservedQuantity());
        BigDecimal available = quantity.subtract(reserved);
        BigDecimal reorder = value(view.getReorderLevel());
        boolean allow = view.getAllowBackorderOverride() != null
                ? view.getAllowBackorderOverride()
                : OversellPolicy.ALLOW.name().equals(policy);
        InventoryStatus status = InventoryStatus.resolve(tracked, allow, available, reorder);
        boolean outOfStock = status == InventoryStatus.OUT_OF_STOCK
                || status == InventoryStatus.BACKORDER;
        boolean orderable = status != InventoryStatus.OUT_OF_STOCK;

        InventoryItemDto dto = new InventoryItemDto();
        dto.setItemType(view.getItemType());
        dto.setItemId(view.getItemId());
        dto.setItemName(view.getItemName());
        dto.setGroupName(view.getGroupName());
        dto.setTracked(tracked);
        dto.setQuantity(quantity);
        dto.setReservedQuantity(reserved);
        dto.setAvailableQuantity(available);
        dto.setReorderLevel(reorder);
        dto.setAllowBackorder(allow);
        dto.setAllowBackorderOverride(view.getAllowBackorderOverride());
        dto.setOutOfStock(outOfStock);
        dto.setOrderable(orderable);
        dto.setStatus(status.name());
        return dto;
    }

    private boolean effectiveAllowBackorder(InventoryStock stock) {
        return effectiveAllowBackorder(stock, oversellPolicy(stock.getStoreId()));
    }

    private boolean effectiveAllowBackorder(InventoryStock stock, String policy) {
        return stock.getAllowBackorder() != null
                ? stock.getAllowBackorder()
                : OversellPolicy.ALLOW.name().equals(policy);
    }

    private String oversellPolicy(Integer storeId) {
        String policy = inventoryMapper.selectOversellPolicy(storeId);
        return policy == null ? OversellPolicy.BLOCK.name() : policy;
    }

    private BusinessBadRequestException insufficient(ReservationItemDto item, BigDecimal available) {
        return new BusinessBadRequestException("exception.inventory.insufficient",
                new Object[]{item.getItemType(), item.getItemId(),
                        available.toPlainString(), item.getQuantity().toPlainString()});
    }

    private static StockMovementType movementType(StockAdjustMode mode, BigDecimal delta) {
        if (mode == StockAdjustMode.RECEIVE || (mode == StockAdjustMode.CORRECTION && delta.signum() > 0)) {
            return StockMovementType.RECEIPT;
        }
        if (mode == StockAdjustMode.WASTE || (mode == StockAdjustMode.CORRECTION && delta.signum() < 0)) {
            return StockMovementType.WASTE;
        }
        return StockMovementType.CORRECTION;
    }


    private static BigDecimal value(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
