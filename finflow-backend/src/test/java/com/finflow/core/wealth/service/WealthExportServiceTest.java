package com.finflow.core.wealth.service;

import com.finflow.core.family.domain.User;
import com.finflow.core.wealth.dto.AssetResponse;
import com.finflow.core.wealth.dto.WealthOverviewResponse;
import com.finflow.core.wealth.enums.AssetType;
import com.finflow.core.wealth.repository.AssetTransactionRepository;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WealthExportServiceTest {

    @Mock
    private WealthAssetService assetService;
    @Mock
    private AssetTransactionRepository transactionRepository;

    @InjectMocks
    private WealthExportService exportService;

    @Test
    @DisplayName("exportPortfolioExcel generates a valid 3-sheet .xlsx workbook with accurate asset totals")
    void exportPortfolioExcel_producesThreeValidSheets() throws Exception {
        User user = User.builder().id(UUID.randomUUID()).fullName("Nguyễn Văn A").email("a@gmail.com").build();
        when(assetService.getOverview(user)).thenReturn(WealthOverviewResponse.builder()
                .totalAssets(new BigDecimal("50000000"))
                .totalCostBasis(new BigDecimal("45000000"))
                .profitLoss(new BigDecimal("5000000"))
                .totalLiabilities(BigDecimal.ZERO)
                .netWorth(new BigDecimal("50000000"))
                .byType(List.of(WealthOverviewResponse.AllocationSlice.builder()
                        .key("SAVINGS").count(1).value(new BigDecimal("50000000")).percent(new BigDecimal("100")).build()))
                .history(List.of(WealthOverviewResponse.NetWorthPoint.builder()
                        .year(2026).month(12).totalAssets(new BigDecimal("50000000"))
                        .totalLiabilities(BigDecimal.ZERO).netWorth(new BigDecimal("50000000")).build()))
                .build());
        when(assetService.listAssets(user, null, false)).thenReturn(List.of(AssetResponse.builder()
                .name("Sổ MB").assetType(AssetType.SAVINGS).institution("MB")
                .costBasis(new BigDecimal("45000000")).currentValue(new BigDecimal("50000000"))
                .profitLoss(new BigDecimal("5000000")).profitLossPercent(new BigDecimal("11.11"))
                .build()));
        when(transactionRepository.findTop10ByUserIdOrderByTransactionDateDescCreatedAtDesc(user.getId()))
                .thenReturn(List.of());

        byte[] bytes = exportService.exportPortfolioExcel(user);

        assertThat(bytes).isNotEmpty();
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            assertThat(wb.getNumberOfSheets()).isEqualTo(3);
            assertThat(wb.getSheetName(0)).isEqualTo("Tổng hợp danh mục");
            assertThat(wb.getSheetName(1)).isEqualTo("Cơ cấu phân bổ");
            assertThat(wb.getSheetName(2)).isEqualTo("Lịch sử & Snapshot");
            assertThat(wb.getSheetAt(0).getRow(3).getCell(1).getNumericCellValue()).isEqualTo(50_000_000.0);
        }
    }
}
