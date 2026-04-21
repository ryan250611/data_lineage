package com.example.lineage;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class LineageControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void shouldReturnDashboardSummary() throws Exception {
        mockMvc.perform(get("/api/dashboard/summary"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.databaseCount").value(3))
            .andExpect(jsonPath("$.tableCount").value(5));
    }

    @Test
    void shouldReturnTableGraph() throws Exception {
        mockMvc.perform(post("/api/lineage/graph/table")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"tableIds\":[\"tbl-dwd-order-detail\"],\"depth\":2}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.nodes.length()").value(5))
            .andExpect(jsonPath("$.edges.length()").value(4));
    }

    @Test
    void shouldReturnRichDemoDetailForDwdOrderDetail() throws Exception {
        mockMvc.perform(get("/api/catalog/tables/tbl-dwd-order-detail"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.columns.length()").value(6))
            .andExpect(jsonPath("$.columns[?(@.columnName=='pay_status')]").isNotEmpty())
            .andExpect(jsonPath("$.columns[?(@.columnName=='channel_code' && @.description=='订单来源渠道编码，用于渠道归因分析与投放效果复盘。')]").isNotEmpty())
            .andExpect(jsonPath("$.table.metrics.length()").value(2))
            .andExpect(jsonPath("$.table.metrics[?(@.name=='支付成功订单金额')]").isNotEmpty())
            .andExpect(jsonPath("$.history.length()").value(5))
            .andExpect(jsonPath("$.history[?(@.category=='METRIC')]").isNotEmpty());
    }
}
