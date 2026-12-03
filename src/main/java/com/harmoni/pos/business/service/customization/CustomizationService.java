package com.harmoni.pos.business.service.customization;

import com.harmoni.pos.component.CallerScope;
import com.harmoni.pos.menu.model.Customization;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Service interface for managing {@link Customization} entities.
 */
public interface CustomizationService {

    default Map<String, Object> listPaginated(String username, int page, int size) {
        return listPaginated(username, null, page, size, "");
    }

    /**
     * Retrieves a paginated list of customizations for the requested brand,
     * optionally filtered by name.
     *
     * @param username the authenticated username, used to resolve the default brand
     * @param brandId  the requested brand, or {@code null} to use the caller's store brand
     * @param page     the page number
     * @param size     the page size
     * @param search   optional name filter
     * @return a map containing pagination metadata and the list of customizations
     */
    Map<String, Object> listPaginated(String username, Integer brandId, int page, int size, String search);

    /**
     * Retrieves a customization by its ID.
     *
     * @param id the customization ID
     * @return an optional containing the customization, or empty if not found
     */
    Optional<Customization> getCustomizationById(Integer id);

    /**
     * Retrieves a customization by its ID and asserts that the caller may access
     * the brand it belongs to.
     *
     * @param id the customization ID
     * @param scope the caller scope, may be {@code null} for unrestricted access
     * @return an optional containing the customization, or empty if not found
     * @throws com.harmoni.pos.exception.ScopeAccessDeniedException if the customization is outside the caller's scope
     */
    Optional<Customization> getCustomizationByIdScoped(Integer id, CallerScope scope);

    /**
     * Retrieves all customizations for a specific brand ID.
     *
     * @param brandId the brand ID
     * @return list of customizations for the brand
     */
    List<Customization> getCustomizationsByBrandId(Integer brandId);

    /**
     * Creates a new customization.
     *
     * @param customization the customization to create
     * @return int if inserted successfully
     */
    int createCustomization(String username, Customization customization);

    /**
     * Updates an existing customization.
     *
     * @param customization the customization with updated data
     * @return int if updated successfully
     */
    int updateCustomization(Customization customization);

    /**
     * Deletes a customization by its ID.
     *
     * @param id the ID of the customization to delete
     * @return int if deleted successfully
     */
    int deleteCustomization(Integer id);
}

