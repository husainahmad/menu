package com.harmoni.pos.http.controller.table;

import org.springframework.security.access.prepost.PreAuthorize;

import com.harmoni.pos.business.service.table.TableService;
import com.harmoni.pos.http.response.RestAPIResponse;
import com.harmoni.pos.menu.model.dto.TableDto;
import com.harmoni.pos.menu.model.dto.TableLayoutDto;
import com.harmoni.pos.menu.model.dto.TableStatusDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST controller for managing Table entities.
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/api/v1/table")
@Slf4j
@PreAuthorize("hasAnyAuthority('table:view', 'operation:read', 'rbac:manage')")
public class TableController {

    private final TableService tableService;

    /**
     * Creates a new Table.
     *
     * @param tableDto the table data transfer object
     * @return ResponseEntity with creation status
     */
    @PostMapping("")
    @PreAuthorize("hasAnyAuthority('table:edit', 'operation:write', 'rbac:manage')")
    public ResponseEntity<RestAPIResponse> create(@Valid @RequestBody TableDto tableDto) {
        int id = tableService.create(tableDto);
        log.debug("Table created {} ", id);
        return new ResponseEntity<>(RestAPIResponse.builder().build(), HttpStatus.CREATED);
    }

    /**
     * Updates an existing Table.
     *
     * @param id       the table ID
     * @param tableDto the table data transfer object
     * @return ResponseEntity with update status
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('table:edit', 'operation:write', 'rbac:manage')")
    public ResponseEntity<RestAPIResponse> update(@PathVariable Integer id,
                                                  @Valid @RequestBody TableDto tableDto) {
        int updated = tableService.update(id, tableDto);
        log.debug("Table updated {} ", updated);
        RestAPIResponse restAPIResponse = RestAPIResponse.builder()
                .httpStatus(HttpStatus.ACCEPTED.value())
                .data(HttpStatus.ACCEPTED)
                .build();
        return new ResponseEntity<>(restAPIResponse, HttpStatus.ACCEPTED);
    }

    /**
     * Updates the floor-plan layout (position and size) of one or more tables.
     *
     * @param layouts the tables' layout, name, capacity, active and shape
     * @return ResponseEntity containing the number of updated tables
     */
    @PutMapping("/layout")
    @PreAuthorize("hasAnyAuthority('table:edit', 'operation:write', 'rbac:manage')")
    public ResponseEntity<RestAPIResponse> updateLayout(@Valid @RequestBody List<TableLayoutDto> layouts) {
        int updated = tableService.updateLayout(layouts);
        RestAPIResponse restAPIResponse = RestAPIResponse.builder()
                .data(updated)
                .httpStatus(HttpStatus.OK.value())
                .build();
        return new ResponseEntity<>(restAPIResponse, HttpStatus.OK);
    }

    /**
     * Retrieves all Tables.
     *
     * @return ResponseEntity containing the list of tables
     */
    @GetMapping("")
    public ResponseEntity<RestAPIResponse> all() {
        RestAPIResponse restAPIResponse = RestAPIResponse.builder()
                .data(tableService.list())
                .httpStatus(HttpStatus.OK.value())
                .build();
        return new ResponseEntity<>(restAPIResponse, HttpStatus.OK);
    }

    /**
     * Retrieves a Table by its ID.
     *
     * @param id the table ID
     * @return ResponseEntity containing the table data
     */
    @GetMapping("/{id}")
    public ResponseEntity<RestAPIResponse> get(@PathVariable Integer id) {
        RestAPIResponse restAPIResponse = RestAPIResponse.builder()
                .data(tableService.get(id))
                .httpStatus(HttpStatus.OK.value())
                .build();
        return new ResponseEntity<>(restAPIResponse, HttpStatus.OK);
    }

    /**
     * Retrieves Tables by Store ID.
     *
     * @param storeId the store ID
     * @return ResponseEntity containing the list of tables for the store
     */
    @GetMapping("/store/{storeId}")
    public ResponseEntity<RestAPIResponse> getByStoreId(@PathVariable Integer storeId) {
        RestAPIResponse restAPIResponse = RestAPIResponse.builder()
                .data(tableService.listByStoreId(storeId))
                .httpStatus(HttpStatus.OK.value())
                .build();
        return new ResponseEntity<>(restAPIResponse, HttpStatus.OK);
    }

    /**
     * Retrieves Tables by Floor ID.
     *
     * @param floorId the floor ID
     * @return ResponseEntity containing the list of tables on the floor
     */
    @GetMapping("/floor/{floorId}")
    public ResponseEntity<RestAPIResponse> getByFloorId(@PathVariable Integer floorId) {
        RestAPIResponse restAPIResponse = RestAPIResponse.builder()
                .data(tableService.listByFloorId(floorId))
                .httpStatus(HttpStatus.OK.value())
                .build();
        return new ResponseEntity<>(restAPIResponse, HttpStatus.OK);
    }

    /**
     * Changes a table's lifecycle status: seat, reserve, request bill or clear.
     *
     * @param id        the table ID
     * @param statusDto the requested status, optional guest count and reason
     * @return ResponseEntity containing the updated table
     */
    @PostMapping("/{id}/status")
    @PreAuthorize("hasAnyAuthority('table:edit', 'operation:write', 'availability:edit', 'rbac:manage')")
    public ResponseEntity<RestAPIResponse> updateStatus(@PathVariable Integer id,
                                                        @Valid @RequestBody TableStatusDto statusDto) {
        RestAPIResponse restAPIResponse = RestAPIResponse.builder()
                .data(tableService.updateStatus(id, statusDto))
                .httpStatus(HttpStatus.OK.value())
                .build();
        return new ResponseEntity<>(restAPIResponse, HttpStatus.OK);
    }

    /**
     * Deletes a Table by its ID.
     *
     * @param id the table ID
     * @return ResponseEntity with deletion status
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('table:edit', 'operation:delete', 'rbac:manage')")
    public ResponseEntity<RestAPIResponse> delete(@PathVariable Integer id) {
        RestAPIResponse restAPIResponse = RestAPIResponse.builder()
                .httpStatus(HttpStatus.OK.value())
                .data(tableService.delete(id))
                .build();
        return new ResponseEntity<>(restAPIResponse, HttpStatus.OK);
    }
}