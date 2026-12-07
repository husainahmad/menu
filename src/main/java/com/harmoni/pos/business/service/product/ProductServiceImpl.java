package com.harmoni.pos.business.service.product;

import com.github.pagehelper.PageInfo;
import com.harmoni.pos.business.service.category.CategoryService;
import com.harmoni.pos.business.service.product.image.ProductImageService;
import com.harmoni.pos.business.service.sku.SkuService;
import com.harmoni.pos.business.service.skutierprice.SkuTierPriceService;
import com.harmoni.pos.business.service.store.tier.StoreTierService;
import com.harmoni.pos.business.service.tier.TierService;
import com.harmoni.pos.business.service.user.UserService;
import com.harmoni.pos.component.CallerScope;
import com.harmoni.pos.exception.BusinessBadRequestException;
import com.harmoni.pos.http.utils.PaginationUtils;
import com.harmoni.pos.menu.mapper.*;
import com.harmoni.pos.menu.model.*;
import com.harmoni.pos.menu.model.dto.add.ProductAddDto;
import com.harmoni.pos.menu.model.dto.ProductSkuDto;
import com.harmoni.pos.menu.model.dto.ProductSkuTierDto;
import com.harmoni.pos.menu.model.dto.edit.ProductEditDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.ObjectUtils;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;
/**
 * Implementation of the {@link ProductService} that handles product management operations.
 * <p>
 * This class is responsible for creating, updating, retrieving, and deleting products,
 * as well as managing related entities like SKUs and tier-based pricing. It coordinates
 * with various service layers to ensure consistent business logic and data integrity.
 * </p>
 *
 * @author husainahmad
 */
@RequiredArgsConstructor
@Service("productService")
@Slf4j
public class ProductServiceImpl implements ProductService {

    /** Default and maximum page sizes for the cursor-paged product list. */
    private static final int DEFAULT_PAGE_SIZE = 50;
    private static final int MAX_PAGE_SIZE = 200;

    // Injected dependencies for data access and related services
    private final ProductMapper productMapper;
    private final SkuService skuService;
    private final TierService tierService;
    private final SkuTierPriceService skuTierPriceService;
    private final CategoryService categoryService;
    private final ProductImageService productImageService;
    private final CustomizationMapper customizationMapper;
    private final CustomizationOptionMapper customizationOptionMapper;
    private final ProductCustomizationService productCustomizationService;
    private final UserService userService;
    private final com.harmoni.pos.business.service.store.StoreService storeService;
    private final StoreTierService storeTierService;
    private final CustomizationOptionTierPriceMapper customizationOptionTierPriceMapper;
    private final InventoryMapper inventoryMapper;
    private final SkuMapper skuMapper;

    /**
     * Creates a new product, including any SKU and customization configuration.
     *
     * @param productDto the DTO containing product details to be added
     * @return the created {@link Product}
     * @throws BusinessBadRequestException if a duplicate product exists or customizations are invalid
     */
    @Override
    public Product create(ProductAddDto productDto) {
        this.selectByNameCategoryId(null, productDto.getName(), productDto.getCategoryId());
        Product product = productDto.toProduct();
        product.setCreatedAt(new Date(System.currentTimeMillis()));
        productMapper.insert(product);
        if (productDto.getCustomizationIds() != null) {
            this.validateCustomizations(productDto.getCustomizationIds(), productDto.getCategoryId());
            this.productCustomizationService.replaceByProductId(productDto.getCustomizationIds(), product.getId());
        }
        return product;
    }

    /**
     * Retrieves a list of products in a specific category with pricing based on user's store tier.
     *
     * @param username the username
     * @param categoryId the ID of the category
     * @return list of {@link Product} with pricing information
     */
    @Override
    public List<Product> selectByCategoryPrice(String username, Integer categoryId) {
        User user = userService.selectByUsername(username);
        StoreTier storeTier = storeTierService.selectByStoreId(user.getStoreId());
        List<Product> products = productMapper.selectByCategoryIdPrice(categoryId, storeTier.getTierPriceId());
        return enrichAvailability(attachCustomizations(products, storeTier.getTierPriceId()),
                user.getStoreId());
    }

    /**
     * One keyset page of category products with the operator's tier pricing.
     * <p>
     * The cursor is the last product id on the page. Asking for one extra row is how
     * {@code hasMore} is learned without a second counting query; that row is dropped
     * before answering, so the client can page until {@code hasMore} is false.
     */
    @Override
    public ProductPage selectByCategoryPricePage(String username, Integer categoryId,
                                                 Integer beforeId, Integer limit) {
        User user = userService.selectByUsername(username);
        StoreTier storeTier = storeTierService.selectByStoreId(user.getStoreId());
        int size = limit == null || limit <= 0
                ? DEFAULT_PAGE_SIZE
                : Math.min(limit, MAX_PAGE_SIZE);

        List<Product> fetched = productMapper.selectByCategoryIdPricePaged(
                categoryId, storeTier.getTierPriceId(), beforeId, size + 1);

        boolean hasMore = fetched.size() > size;
        List<Product> page = hasMore ? new ArrayList<>(fetched.subList(0, size)) : fetched;

        Integer nextCursor = null;
        if (hasMore && !page.isEmpty()) {
            Product last = page.get(page.size() - 1);
            nextCursor = last == null ? null : last.getId();
        }
        return new ProductPage()
                .setProducts(enrichAvailability(attachCustomizations(page, storeTier.getTierPriceId()),
                        user.getStoreId()))
                .setHasMore(hasMore)
                .setNextCursor(nextCursor);
    }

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
    @Override
    public ProductPage selectByBrandPricePage(Integer brandId, Integer tierId,
                                              Integer beforeId, String search, Integer limit) {
        int size = limit == null || limit <= 0
                ? DEFAULT_PAGE_SIZE
                : Math.min(limit, MAX_PAGE_SIZE);

        List<Product> fetched = productMapper.selectByBrandIdPricePaged(
                brandId, tierId, beforeId, search, size + 1);

        boolean hasMore = fetched.size() > size;
        List<Product> page = hasMore ? new ArrayList<>(fetched.subList(0, size)) : fetched;

        Integer nextCursor = null;
        if (hasMore && !page.isEmpty()) {
            Product last = page.get(page.size() - 1);
            nextCursor = last == null ? null : last.getId();
        }
        return new ProductPage()
                .setProducts(page)
                .setHasMore(hasMore)
                .setNextCursor(nextCursor);
    }

    /**
     * Retrieves all products in a specific category, with their customizations.
     * <p>
     * Customizations and their options are attached, including every tier's price rather
     * than one store's: this endpoint carries no operator, so there is no tier to filter
     * by, and it feeds the management screens where seeing all of them is the point. This
     * matches the paginated {@code /category/{categoryId}/{brandId}} endpoint. An ordering
     * screen wants the other one, {@code /category/{id}/price}, which resolves the
     * operator's tier.
     *
     * @param categoryId the ID of the category
     * @return list of {@link Product}
     */
    @Override
    public List<Product> selectByCategory(Integer categoryId) {
        com.github.pagehelper.PageHelper.clearPage();
        return attachCustomizations(productMapper.selectByCategoryId(categoryId), null);
    }

    /**
     * Retrieves paginated list of products filtered by category, brand, and optional search keyword.
     *
     * @param categoryId the ID of the category
     * @param brandId    the ID of the brand
     * @param page       the current page number
     * @param size       the number of records per page
     * @param search     optional search keyword
     * @return paginated map with product data and metadata
     */
    @Override
    public Map<String, Object> selectByCategoryBrand(Integer categoryId, Integer brandId, int page, int size, String search) {
        PaginationUtils.applyPagination(page, size);
        Map<String, Object> paginationData = new HashMap<>();
        List<Product> products = getProducts(categoryId, brandId, search);
        PageInfo<Product> productPageInfo = new PageInfo<>(products);

        productPageInfo.setList(attachCustomizations(populateSkus(products), null));

        paginationData.put("page", productPageInfo.getPages());
        paginationData.put("size", productPageInfo.getSize());
        paginationData.put("total", productPageInfo.getTotal());
        paginationData.put("data", productPageInfo.getList());
        paginationData.put("navigate", productPageInfo.getNavigatepageNums());

        return paginationData;
    }

    /**
     * Helper method to get products by category and brand with optional search keyword.
     *
     * @param categoryId the category ID
     * @param brandId    the brand ID
     * @param search     search keyword
     * @return list of products
     */
    private List<Product> getProducts(Integer categoryId, Integer brandId, String search) {
        return productMapper.selectByCategoryIdBrandId(categoryId, brandId, search);
    }

    /**
     * Batch-fetches SKUs for the given products and attaches them.
     *
     * @param products list of products
     * @return list of products with SKUs populated
     */
    private List<Product> populateSkus(List<Product> products) {
        if (ObjectUtils.isEmpty(products)) {
            return products;
        }

        List<Integer> productIds = products.stream()
                .map(Product::getId)
                .filter(id -> !ObjectUtils.isEmpty(id))
                .toList();

        if (ObjectUtils.isEmpty(productIds)) {
            return products;
        }

        List<Sku> skus = skuService.selectByProductIds(productIds);
        Map<Integer, List<Sku>> skusByProductId = skus.stream()
                .collect(Collectors.groupingBy(Sku::getProductId));

        products.forEach(product -> product.setSkus(
                skusByProductId.getOrDefault(product.getId(), Collections.emptyList())));

        return products;
    }

    /**
     * Batch-fetches the customizations assigned to the given products and attaches them.
     * Option tier prices are attached as well: when {@code tierId} is non-null, only prices
     * matching that Tier are included (POS ordering path); otherwise all tier prices are returned
     * (admin management paths).
     *
     * @param products list of products
     * @param tierId   optional Tier ID to filter option tier prices; {@code null} returns all tier prices
     * @return list of products with customizations populated
     */
    private List<Product> attachCustomizations(List<Product> products, Integer tierId) {
        if (ObjectUtils.isEmpty(products)) {
            return products;
        }

        List<Integer> productIds = products.stream()
                .map(Product::getId)
                .filter(id -> !ObjectUtils.isEmpty(id))
                .distinct()
                .toList();

        if (ObjectUtils.isEmpty(productIds)) {
            return products;
        }

        List<ProductCustomization> links = productCustomizationService.getByProductIds(productIds);
        Map<Integer, List<ProductCustomization>> linksByProductId = links.stream()
                .collect(Collectors.groupingBy(ProductCustomization::getProductId));

        List<Integer> customizationIds = links.stream()
                .map(ProductCustomization::getCustomizationId)
                .filter(id -> !ObjectUtils.isEmpty(id))
                .distinct()
                .toList();

        Map<Integer, Customization> customizationsById = ObjectUtils.isEmpty(customizationIds)
                ? Collections.emptyMap()
                : customizationMapper.selectByIds(customizationIds).stream()
                        .collect(Collectors.toMap(Customization::getId, c -> c));

        if (!customizationsById.isEmpty()) {
            List<CustomizationOption> options =
                    customizationOptionMapper.selectByCustomizationIds(new ArrayList<>(customizationsById.keySet()));

            List<Integer> optionIds = options.stream()
                    .map(CustomizationOption::getId)
                    .filter(id -> !ObjectUtils.isEmpty(id))
                    .distinct()
                    .toList();

            if (!optionIds.isEmpty()) {
                List<CustomizationOptionTierPrice> tierPrices = (tierId == null)
                        ? customizationOptionTierPriceMapper.selectByOptionIds(optionIds)
                        : customizationOptionTierPriceMapper.selectByOptionIdsAndTierId(optionIds, tierId);
                Map<Integer, List<CustomizationOptionTierPrice>> tierPricesByOptionId = tierPrices.stream()
                        .collect(Collectors.groupingBy(CustomizationOptionTierPrice::getCustomizationOptionId));
                options.forEach(option -> option.setTierPrices(
                        tierPricesByOptionId.getOrDefault(option.getId(), Collections.emptyList())));
            }

            Map<Integer, List<CustomizationOption>> optionsByCustomizationId =
                    options.stream().collect(Collectors.groupingBy(CustomizationOption::getCustomizationId));
            customizationsById.values().forEach(customization ->
                    customization.setCustomizationOptions(
                            optionsByCustomizationId.getOrDefault(customization.getId(), Collections.emptyList())));
        }

        products.forEach(product -> product.setCustomizations(withEffectiveRules(
                linksByProductId.getOrDefault(product.getId(), Collections.emptyList()),
                customizationsById)));

        return products;
    }

    /**
     * Attaches store-level availability to the SKUs and customization options in the
     * product page. A missing or untracked stock row means the item is always sellable.
     */
    private List<Product> enrichAvailability(List<Product> products, Integer storeId) {
        if (ObjectUtils.isEmpty(products) || storeId == null) {
            return products;
        }
        String policy = inventoryMapper.selectOversellPolicy(storeId);
        Map<Integer, InventoryStock> skuStocks =
                stocks(storeId, InventoryItemType.SKU, skuIds(products));
        Map<Integer, InventoryStock> optionStocks =
                stocks(storeId, InventoryItemType.CUSTOMIZATION_OPTION, optionIds(products));

        products.stream()
                .filter(Objects::nonNull)
                .forEach(product -> {
                    applySkuAvailability(product, policy, skuStocks);
                    applyOptionAvailability(product, policy, optionStocks);
                });
        return products;
    }

    private static List<Integer> skuIds(List<Product> products) {
        return products.stream()
                .filter(Objects::nonNull)
                .map(Product::getSkus)
                .filter(Objects::nonNull)
                .flatMap(List::stream)
                .filter(Objects::nonNull)
                .map(Sku::getId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
    }

    private static List<Integer> optionIds(List<Product> products) {
        return products.stream()
                .filter(Objects::nonNull)
                .map(Product::getCustomizations)
                .filter(Objects::nonNull)
                .flatMap(List::stream)
                .filter(Objects::nonNull)
                .map(Customization::getCustomizationOptions)
                .filter(Objects::nonNull)
                .flatMap(List::stream)
                .filter(Objects::nonNull)
                .map(CustomizationOption::getId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
    }

    private Map<Integer, InventoryStock> stocks(Integer storeId, InventoryItemType itemType,
                                                List<Integer> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return inventoryMapper.selectStocks(storeId, itemType, ids).stream()
                .collect(Collectors.toMap(InventoryStock::getItemId, stock -> stock, (a, b) -> a));
    }

    private static void applySkuAvailability(Product product, String policy,
                                             Map<Integer, InventoryStock> stocks) {
        boolean anyOrderable = false;
        boolean anySku = false;
        boolean allOutOfStock = true;
        for (Sku sku : nullSafe(product.getSkus())) {
            if (sku == null) {
                continue;
            }
            anySku = true;
            applyStock(stocks.get(sku.getId()), policy,
                    sku::setTrackInventory, sku::setAvailableQuantity,
                    sku::setOutOfStock, sku::setOrderable, sku::setBackorderAllowed);
            anyOrderable |= Boolean.TRUE.equals(sku.getOrderable());
            allOutOfStock &= Boolean.TRUE.equals(sku.getOutOfStock());
        }
        product.setOutOfStock(anySku && allOutOfStock);
        product.setOrderable(!anySku || anyOrderable);
    }

    private static void applyOptionAvailability(Product product, String policy,
                                                Map<Integer, InventoryStock> stocks) {
        for (Customization customization : nullSafe(product.getCustomizations())) {
            if (customization == null) {
                continue;
            }
            for (CustomizationOption option : nullSafe(customization.getCustomizationOptions())) {
                if (option == null) {
                    continue;
                }
                applyStock(stocks.get(option.getId()), policy,
                        option::setTrackInventory, option::setAvailableQuantity,
                        option::setOutOfStock, option::setOrderable, option::setBackorderAllowed);
            }
        }
    }

    private static <T> List<T> nullSafe(List<T> values) {
        return values == null ? List.of() : values;
    }

    private static void applyStock(InventoryStock stock, String policy,
                                   java.util.function.Consumer<Boolean> tracked,
                                   java.util.function.Consumer<BigDecimal> available,
                                   java.util.function.Consumer<Boolean> outOfStock,
                                   java.util.function.Consumer<Boolean> orderable,
                                   java.util.function.Consumer<Boolean> backorderAllowed) {
        if (stock == null || !Boolean.TRUE.equals(stock.getTracked())) {
            tracked.accept(false);
            available.accept(null);
            outOfStock.accept(false);
            orderable.accept(true);
            backorderAllowed.accept(false);
            return;
        }
        boolean allow = stock.getAllowBackorder() != null
                ? stock.getAllowBackorder()
                : OversellPolicy.ALLOW.name().equals(policy);
        BigDecimal quantity = stock.availableQuantity();
        tracked.accept(true);
        available.accept(quantity);
        boolean empty = quantity.signum() <= 0;
        outOfStock.accept(empty);
        backorderAllowed.accept(allow);
        orderable.accept(allow || !empty);
    }

    /**
     * Rewrites a product's customizations so each one carries the rules that actually apply
     * to that product.
     * <p>
     * A customization has its own defaults, and the link to a product can override them. A
     * menu showing "pick a size, one only" for a product configured to demand three
     * toppings lets the customer complete the sale wrongly and then have it rejected at
     * confirmation, so the effective rules are what a caller needs to see.
     * <p>
     * The rewrite produces new {@link Customization} instances rather than mutating the
     * shared ones. The same customization is commonly attached to many products, each with
     * its own overrides, and mutating in place would make the last product visited rewrite
     * the answer for all the others. The options list is shared deliberately: it is the
     * same set of options and the same tier prices, only the rules differ per product.
     *
     * @param links    the customization assignments for this product, carrying any overrides
     * @param byId     the customizations those links point at
     * @return the customizations to attach to this product, with effective rules applied
     */
    private static List<Customization> withEffectiveRules(List<ProductCustomization> links,
                                                           Map<Integer, Customization> byId) {
        return links.stream()
                .map(ProductCustomization::getCustomizationId)
                .map(byId::get)
                .filter(Objects::nonNull)
                .map(customization -> withEffectiveRules(linkFor(links, customization), customization))
                .toList();
    }

    /**
     * Applies one product's overrides to a copy of the customization's defaults.
     *
     * @param link           the assignment carrying the overrides, possibly {@code null}
     * @param customization  the customization's own defaults
     * @return a copy carrying the rules that apply to this product
     */
    private static Customization withEffectiveRules(ProductCustomization link,
                                                    Customization customization) {
        Customization effective = new Customization();
        effective.setId(customization.getId());
        effective.setName(customization.getName());
        effective.setDescription(customization.getDescription());
        effective.setSelectionType(customization.getSelectionType());
        effective.setBrandId(customization.getBrandId());
        effective.setIsDeleted(customization.getIsDeleted());
        effective.setCreatedAt(customization.getCreatedAt());
        effective.setUpdatedAt(customization.getUpdatedAt());
        effective.setDeletedAt(customization.getDeletedAt());
        effective.setCustomizationOptions(customization.getCustomizationOptions());

        if (link == null) {
            return effective;
        }
        effective.setRequired(ProductCustomizationServiceImpl.effectiveRequired(link, customization));
        effective.setMinimumSelection(ProductCustomizationServiceImpl.effectiveMin(link, customization));
        effective.setMaximumSelection(ProductCustomizationServiceImpl.effectiveMax(link, customization));
        return effective;
    }

    private static ProductCustomization linkFor(List<ProductCustomization> links, Customization customization) {
        return links.stream()
                .filter(link -> customization.getId().equals(link.getCustomizationId()))
                .findFirst()
                .orElse(null);
    }

    /**
     * Validates that all customization IDs exist and belong to the same brand as the product's category.
     *
     * @param customizationIds the customization IDs to validate
     * @param categoryId       the category ID of the product
     * @throws BusinessBadRequestException if a customization is missing or belongs to another brand
     */
    private void validateCustomizations(List<Integer> customizationIds, Integer categoryId) {
        if (ObjectUtils.isEmpty(customizationIds)) {
            return;
        }

        List<Integer> distinctIds = customizationIds.stream()
                .filter(id -> !ObjectUtils.isEmpty(id))
                .distinct()
                .toList();

        if (distinctIds.isEmpty()) {
            return;
        }

        List<Customization> customizations = customizationMapper.selectByIds(distinctIds);
        Set<Integer> foundIds = customizations.stream()
                .map(Customization::getId)
                .collect(Collectors.toSet());
        if (foundIds.size() != distinctIds.size()) {
            throw new BusinessBadRequestException("exception.customization.id.badRequest.notFound", null);
        }

        Integer brandId = categoryService.get(categoryId).getBrandId();
        boolean brandMismatch = customizations.stream()
                .anyMatch(customization -> !brandId.equals(customization.getBrandId()));
        if (brandMismatch) {
            throw new BusinessBadRequestException("exception.customization.brand.badRequest.mismatch", null);
        }
    }

    /**
     * Retrieves a single product by its ID.
     *
     * @param id the product ID
     * @return the {@link Product}
     * @throws BusinessBadRequestException if product not found
     */
    @Override
    public Product get(Integer id) {
        Product product = productMapper.selectByPrimaryKey(id);
        if (ObjectUtils.isEmpty(product)) {
            throw new BusinessBadRequestException("exception.product.id.badRequest.notFound", null);
        }
        product.setProductImage(this.productImageService.selectByProductId(id));
        return attachCustomizations(List.of(product), null).get(0);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Product getScoped(Integer id, CallerScope scope) {
        Product product = get(id);
        if (scope != null) {
            Category category = categoryService.get(product.getCategoryId());
            scope.requireBrandOf(category.getBrandId(), "Product", id);
        }
        return product;
    }

    @Override
    public List<Product> getForRecommendations(Integer storeId, List<Integer> productIds) {
        if (ObjectUtils.isEmpty(productIds)) {
            return List.of();
        }
        var store = storeService.get(storeId);
        Integer brandId = store.getChain() == null ? -1 : store.getChain().getBrandId();
        var storeTier = storeTierService.selectByStoreId(storeId);

        List<Product> products = productMapper.selectByIds(productIds, brandId);
        if (ObjectUtils.isEmpty(products)) {
            return List.of();
        }

        List<Integer> foundProductIds = products.stream()
                .map(Product::getId)
                .filter(Objects::nonNull)
                .toList();
        List<Sku> skus = skuService.selectByProductIds(foundProductIds);
        List<Integer> skuIds = skus.stream()
                .map(Sku::getId)
                .filter(Objects::nonNull)
                .toList();
        List<Sku> priced = storeTier == null || skuIds.isEmpty()
                ? skus
                : skuMapper.selectPriceByIdsAndTierId(skuIds, storeTier.getTierPriceId());
        Map<Integer, List<Sku>> skusByProduct = priced.stream()
                .collect(Collectors.groupingBy(Sku::getProductId));
        products.forEach(product -> product.setSkus(
                skusByProduct.getOrDefault(product.getId(), List.of())));

        List<Product> enriched = enrichAvailability(attachCustomizations(products,
                storeTier == null ? null : storeTier.getTierPriceId()), storeId);
        enriched.forEach(product -> product.setRequiresCustomization(
                product.getCustomizations() != null && product.getCustomizations().stream()
                        .anyMatch(customization -> Boolean.TRUE.equals(customization.getRequired())
                                || customization.getMinimumSelection() != null
                                && customization.getMinimumSelection() > 0)));
        return enriched;
    }

    /**
     * Retrieves multiple products by a list of IDs and JWT token to validate brand access.
     *
     * @param ids      list of product IDs
     * @param jwtToken JWT token
     * @return list of {@link Product}
     */
    @Override
    public List<Product> getByList(List<Integer> ids, String username) {
        User user = this.userService.selectByUsername(username);
        List<Product> products = productMapper.selectByIds(ids, user.getStore().getChain().getBrandId());
        return attachCustomizations(products, null);
    }

    /**
     * Validates if a product with the given name exists in a category.
     *
     * @param id         optional product ID to exclude from check
     * @param name       the product name
     * @param categoryId the category ID
     * @throws BusinessBadRequestException if a duplicate exists
     */
    @Override
    public void selectByNameCategoryId(Integer id, String name, Integer categoryId) {
        Product product = productMapper.selectByNameCategoryId(name, categoryId);
        if (!ObjectUtils.isEmpty(product) && id == null) {
            throw new BusinessBadRequestException("exception.product.badRequest.duplicate", null);
        }
    }

    /**
     * Updates product SKUs and their corresponding tier-based pricing.
     *
     * @param productId     the product ID
     * @param productSkuDto the DTO containing SKU and tier pricing info
     */
    @Override
    public void updateProductSku(Integer productId, ProductSkuDto productSkuDto) {
        Product product = this.get(productId);
        boolean isIgnoreUpdateProduct = false;
        Category category = this.categoryService.get(productSkuDto.getCategoryId());

        if (product.getName().equals(productSkuDto.getName()) &&
                product.getCategoryId().equals(productSkuDto.getCategoryId())) {
            isIgnoreUpdateProduct = true;
        }

        if (!isIgnoreUpdateProduct) {
            product.setName(productSkuDto.getName());
            product.setCategoryId(category.getId());
            product.setUpdatedAt(new Date(System.currentTimeMillis()));
            this.productMapper.updateByPrimaryKey(product);
        }

        List<Integer> skuIds = new ArrayList<>();
        List<Sku> skus = new ArrayList<>();
        List<Integer> tierIds = new ArrayList<>();

        Sku sku;
        for (ProductSkuTierDto skuDto : productSkuDto.getSkus()) {
            skuIds.add(skuDto.getId());
            sku = setSku(skuDto.getId(), skuDto.getName(), productSkuDto.getId());
            skus.add(sku);
            tierIds.add(skuDto.getTierPrice().getId());
        }

        this.skuService.compareListSkus(skus, skuIds);
        this.skuService.validateSkuName(this.skuService.selectByProductId(product.getId()), skus);
        this.skuService.updateBulk(skus);
        this.skuService.setSkuIdInListSkus(skus, this.skuService.selectByProductId(productId));
        this.tierService.validateTierByIds(tierIds);

        List<SkuTierPrice> skuTierPrices = new ArrayList<>();
        for (ProductSkuTierDto skuDto : productSkuDto.getSkus()) {
            sku = skus.stream().filter(s -> s.getName().equals(skuDto.getName())).findAny().orElse(null);
            if (sku != null) {
                skuTierPrices.add(setTierPrice(sku.getId(), skuDto.getTierPrice().getId(),
                        skuDto.getTierPrice().getPrice()));
            }
        }

        this.skuTierPriceService.insetOrUpdateBulk(skuTierPrices);
    }

    /**
     * Updates a product including name, category, and customization assignments.
     * Passing {@code customizationIds: null} leaves existing customization links unchanged;
     * passing an empty list clears all links.
     *
     * @param productEditDto the DTO containing updated product info
     * @return the updated {@link Product}
     * @throws BusinessBadRequestException if a duplicate name exists or customizations are invalid
     */
    @Override
    public Product update(ProductEditDto productEditDto) {
        this.selectByNameCategoryId(productEditDto.getId(), productEditDto.getName(), productEditDto.getCategoryId());
        Product product = productEditDto.toProduct();
        product.setUpdatedAt(new Date(System.currentTimeMillis()));
        productMapper.updateByPrimaryKey(product);
        if (productEditDto.getCustomizationIds() != null) {
            this.validateCustomizations(productEditDto.getCustomizationIds(), productEditDto.getCategoryId());
            this.productCustomizationService.replaceByProductId(productEditDto.getCustomizationIds(), productEditDto.getId());
        }
        return product;
    }

    /**
     * Deletes a product and its related SKUs.
     *
     * @param id the product ID
     * @return number of deleted records
     */
    @Override
    public int delete(Integer id) {
        skuService.deleteSkuByProductId(id);
        return productMapper.deleteByPrimaryKey(id, true, new Date(System.currentTimeMillis()));
    }

    @Override
    public List<Product> searchByProductName(String productName) {
        if (productName == null || productName.isBlank()) return List.of();
        return productMapper.searchByProductName(productName.trim());
    }

    /**
     * Constructs a {@link Sku} object.
     *
     * @param skuId     the SKU ID
     * @param skuName   the name of the SKU
     * @param productId the associated product ID
     * @return constructed {@link Sku}
     */
    private Sku setSku(Integer skuId, String skuName, Integer productId) {
        Sku sku = new Sku();
        sku.setId(skuId <= 0 ? null : skuId);
        sku.setName(skuName);
        sku.setProductId(productId);
        sku.setUpdatedAt(new Date(System.currentTimeMillis()));
        return sku;
    }

    /**
     * Constructs a {@link SkuTierPrice} object.
     *
     * @param skuId       the SKU ID
     * @param tierPriceId the Tier ID
     * @param price       the price for the tier
     * @return constructed {@link SkuTierPrice}
     */
    private SkuTierPrice setTierPrice(Integer skuId, Integer tierPriceId, BigDecimal price) {
        SkuTierPrice skuTierPrice = new SkuTierPrice();
        skuTierPrice.setSkuId(skuId);
        skuTierPrice.setTierId(tierPriceId);
        skuTierPrice.setPrice(price);
        return skuTierPrice;
    }
}
