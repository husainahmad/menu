package com.harmoni.pos.business.service.product;

import com.harmoni.pos.component.CallerScope;
import com.harmoni.pos.menu.model.Product;
import com.harmoni.pos.menu.model.ProductPage;
import com.harmoni.pos.menu.model.dto.add.ProductAddDto;
import com.harmoni.pos.menu.model.dto.ProductSkuDto;
import com.harmoni.pos.menu.model.dto.edit.ProductEditDto;

import java.util.List;
import java.util.Map;

/**
 * Service interface for managing product-related operations.
 */
public interface ProductService {

    /**
     * Creates a new product using the given DTO.
     *
     * @param productDto the DTO containing product details to be added
     * @return the created product
     */
    Product create(ProductAddDto productDto);

    /**
     * Retrieves products by category ID and user-based pricing context using the JWT token.
     *
     * @param username the username
     * @param categoryId the category ID to filter products
     * @return list of products with contextual pricing
     */
    List<Product> selectByCategoryPrice(String username, Integer categoryId);

    /**
     * Retrieves one keyset page of products by category with the operator's tier pricing.
     *
     * @param username   the username, used to resolve the store and its price tier
     * @param categoryId the category id; {@code -1} means every category
     * @param beforeId   return only products with an id lower than this; null for the first page
     * @param limit      the maximum number of products to return
     * @return one page of products plus the next cursor
     */
    ProductPage selectByCategoryPricePage(String username, Integer categoryId,
                                          Integer beforeId, Integer limit);

    /**
     * Retrieves one keyset page of products by brand with the given tier pricing.
     *
     * @param brandId  the brand id
     * @param tierId   the tier id used to resolve prices
     * @param beforeId return only products with an id lower than this; null for the first page
     * @param search   optional product-name search term
     * @param limit    the maximum number of products to return
     * @return one page of products plus the next cursor
     */
    ProductPage selectByBrandPricePage(Integer brandId, Integer tierId,
                                       Integer beforeId, String search, Integer limit);

    /**
     * Retrieves products by category ID.
     *
     * @param categoryId the category ID
     * @return list of products
     */
    List<Product> selectByCategory(Integer categoryId);

    /**
     * Retrieves paginated and optionally filtered products by category and brand.
     *
     * @param categoryId the category ID
     * @param brandId    the brand ID
     * @param page       the page number (starting from 1)
     * @param size       the page size
     * @param search     optional search keyword for product name or description
     * @return a map containing paginated product data and metadata
     */
    Map<String, Object> selectByCategoryBrand(Integer categoryId, Integer brandId, int page, int size, String search);

    /**
     * Retrieves a product by its unique ID.
     *
     * @param id the product ID
     * @return the product
     */
    Product get(Integer id);

    /**
     * Retrieves a product by its ID and asserts that the caller may access the
     * brand of the category it belongs to.
     *
     * @param id    the product ID
     * @param scope the caller scope, may be {@code null} for unrestricted access
     * @return the product
     * @throws com.harmoni.pos.exception.ScopeAccessDeniedException if the product is outside the caller's scope
     */
    Product getScoped(Integer id, CallerScope scope);

    /**
     * Retrieves a list of products by their IDs and enriches based on the provided JWT token.
     *
     * @param ids      list of product IDs
     * @param jwtToken JWT token for user-specific data enrichment
     * @return list of products
     */
    List<Product> getByList(List<Integer> ids, String username);

    /**
     * Resolves products with their orderable SKUs and tier prices for a store.
     * Used by internal recommendation callers.
     *
     * @param storeId    the store whose tier and stock apply
     * @param productIds the products to resolve
     * @return the products, with SKUs and availability attached
     */
    List<Product> getForRecommendations(Integer storeId, List<Integer> productIds);

    /**
     * Validates if a product name already exists in a category (for uniqueness check).
     *
     * @param id         current product ID (for update context)
     * @param name       name of the product to check
     * @param categoryId the category ID the product belongs to
     * @throws com.harmoni.pos.exception.BusinessBadRequestException if name already exists
     */
    void selectByNameCategoryId(Integer id, String name, Integer categoryId);

    /**
     * Updates the SKU-related details of a product.
     *
     * @param productId     ID of the product to update
     * @param productSkuDto the DTO containing SKU details to be updated
     */
    void updateProductSku(Integer productId, ProductSkuDto productSkuDto);

    /**
     * Updates a product using the provided edit DTO.
     *
     * @param productEditDto the DTO containing updated product details
     * @return the updated product
     */
    Product update(ProductEditDto productEditDto);

    /**
     * Deletes a product by its ID.
     *
     * @param id the product ID
     * @return number of rows affected
     */
    int delete(Integer id);

    /**
     * Search products by product name LIKE (for AI).
     * @param productName the product name keyword
     * @return list of matching products
     */
    List<Product> searchByProductName(String productName);
}
