package com.harmoni.pos.http.controller.table;

import com.harmoni.pos.business.service.table.TableService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class TableControllerTest {

    @Mock
    private TableService tableService;

    @InjectMocks
    private TableController tableController;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(tableController).build();
    }

    @Test
    void updateLayoutPersistsPositionsAndReturnsCount() throws Exception {
        when(tableService.updateLayout(anyList())).thenReturn(2);

        mockMvc.perform(put("/api/v1/table/layout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[{\"id\":1,\"posX\":10,\"posY\":20,\"width\":15,\"height\":12},"
                                + "{\"id\":2,\"posX\":40,\"posY\":5,\"width\":20,\"height\":20}]"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.httpStatus").value(200))
                .andExpect(jsonPath("$.data").value(2));

        verify(tableService).updateLayout(anyList());
    }
}
