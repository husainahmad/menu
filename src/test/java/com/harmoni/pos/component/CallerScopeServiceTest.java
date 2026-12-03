package com.harmoni.pos.component;

import com.harmoni.pos.menu.mapper.ChainMapper;
import com.harmoni.pos.menu.mapper.StoreMapper;
import com.harmoni.pos.menu.model.Chain;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CallerScopeServiceTest {

    @Mock
    private ChainMapper chainMapper;

    @Mock
    private StoreMapper storeMapper;

    @InjectMocks
    private CallerScopeService service;

    @Test
    void zeroBrandScopeFallsBackToTheLegacyUnrestrictedScope() {
        CallerScope scope = service.resolve("BRAND:0");

        assertTrue(scope.isGlobal());
    }

    @Test
    void malformedBrandScopeStaysClosed() {
        CallerScope scope = service.resolve("BRAND:not-a-number");

        assertFalse(scope.isGlobal());
        assertTrue(scope.getBrandIds().isEmpty());
        assertTrue(scope.getChainIds().isEmpty());
        assertTrue(scope.getStoreIds().isEmpty());
    }

    @Test
    void validBrandScopeExpandsItsChains() {
        Chain chain = new Chain().setId(10).setBrandId(1);
        when(chainMapper.selectByBrandId(1)).thenReturn(List.of(chain));
        when(storeMapper.selectAllByChainId(10, null, null)).thenReturn(List.of());

        CallerScope scope = service.resolve("BRAND:1");

        assertFalse(scope.isGlobal());
        assertTrue(scope.getBrandIds().contains(1));
        assertTrue(scope.getChainIds().contains(10));
    }
}
