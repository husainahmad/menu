---
name: pos-menu
description: Use when editing the POS Harmoni menu service, catalogue, brands/chains/stores, categories, products, SKUs, tiers and tier prices, customizations, promotions and stacking, tables/floors, kitchen routing, or internal order-validation and scope endpoints.
---

# POS Menu

## Role

Owns the catalogue and organisation configuration for POS Harmoni. Database:
`db-harmoni-master`. It validates sellable baskets and calculates promotion prices for the order
service; it does not own orders or payments.

Pair with `pos-platform` for cross-service contracts.

## Key areas

```text
src/main/java/com/harmoni/pos/
├── http/controller          # REST controllers by module
├── http/filter              # PermissionInterceptor
├── business/service         # brand, chain, store, category, product, sku,
│                            # customization, tier, promotion, table, floor,
│                            # service, kitchen, user
├── business/service/promotion/engine     # rules, targets, stacking
├── business/service/promotion/pricing    # PromotionPricingService
├── business/service/validation           # OrderItemValidationService
├── menu/mapper + menu/model              # MyBatis mappers and models
├── component                # SecurityConfig, HeaderAuthoritiesFilter, CallerScope*
└── config                   # DbMenuSQLConfig, Auth/Imgbb/JWT/RBAC properties
```

## Build and run

```bash
./mvnw test
./mvnw spring-boot:run
```

## Domain invariants

- Brand → chain → store hierarchy; stores select price/menu/service tiers.
- Prices are tier-scoped; never assume one global product/SKU price.
- Promotion evaluation is fail-closed: if pricing cannot be computed, do not silently charge full
  price in a way that hides a failure.
- `POST /api/v1/promotion/price` is pure pricing and must not persist an order.
- `/internal/v1/menu/**` endpoints are for sibling services on the internal network.
- `GET /internal/v1/menu/scope/stores` expands caller scope; never widen access on malformed headers.
- The order database belongs to the order service; do not write order tables from menu.

## Workflows

### Add or change catalogue/configuration data

1. Update the model, mapper XML/interface, service, and controller together.
2. Check tier-specific pricing and menu/service availability.
3. Check brand/chain/store scope filters.
4. Add or update schema/migration SQL if persistence changes.
5. Add tests for the affected business service and controller contract.

### Change promotions

1. Inspect `PromotionEngineImpl`, rule parsing, targets, scope, schedules, and stacking policy.
2. Add tests for eligibility, per-line calculation, caps, and stacking.
3. Verify `POST /api/v1/promotion/price` remains side-effect free.
4. Coordinate with order-service tests because checkout depends on this contract.

### Change basket validation

1. Update `OrderItemValidationService` and the internal request/response model.
2. Preserve "refuse unsellable baskets with a reason" behavior.
3. Keep response names/prices catalogue-authoritative.
4. Update order-service consumer tests.

## Pitfalls

- Do not duplicate promotion math in the order service or clients.
- Do not return unpriced or partially priced lines as if they were valid.
- Do not expose internal endpoints through public routes without review.
- Do not write to `db-harmoni-pos-transaction`.
- Do not assume a SKU exists across all tiers/stores.
- Do not bypass `CallerScopeFilter`/scope expansion for scoped data.

## Verification

- `./mvnw test`
- Exercise the affected public endpoint through the gateway.
- Exercise internal validation/pricing contracts with an order-service request.
- Check scope behavior with store, chain, brand, and global callers.
