package com.finflow.core.wealth.service;

import com.finflow.core.exception.WealthException;
import com.finflow.core.family.domain.User;
import com.finflow.core.wealth.domain.AssetTransaction;
import com.finflow.core.wealth.dto.AssetResponse;
import com.finflow.core.wealth.dto.WealthOverviewResponse;
import com.finflow.core.wealth.enums.AssetType;
import com.finflow.core.wealth.repository.AssetTransactionRepository;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

@Service
@RequiredArgsConstructor
public class WealthExportService {
    private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");

    private final WealthAssetService assetService;
    private final AssetTransactionRepository transactionRepository;

    @Transactional(readOnly = true)
    public byte[] exportPortfolioExcel(User user) {
        WealthOverviewResponse overview = assetService.getOverview(user);
        List<AssetResponse> assets = assetService.listAssets(user, null, false);
        List<AssetTransaction> recentTx = transactionRepository
                .findTop10ByUserIdOrderByTransactionDateDescCreatedAtDesc(user.getId());

        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            DataFormat dataFormat = workbook.createDataFormat();

            CellStyle headerStyle = workbook.createCellStyle();
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            CellStyle vndStyle = workbook.createCellStyle();
            vndStyle.setDataFormat(dataFormat.getFormat("#,##0"));

            CellStyle pctStyle = workbook.createCellStyle();
            pctStyle.setDataFormat(dataFormat.getFormat("0.0\"%\""));

            // Sheet 1: Tổng hợp danh mục
            Sheet s1 = workbook.createSheet("Tổng hợp danh mục");
            int r1 = 0;
            Row titleRow = s1.createRow(r1++);
            titleRow.createCell(0).setCellValue("BÁO CÁO TÀI SẢN CÁ NHÂN - FINFLOW");
            Row metaRow = s1.createRow(r1++);
            metaRow.createCell(0).setCellValue("Chủ sở hữu: " + user.getFullName());
            metaRow.createCell(3).setCellValue("Ngày xuất: " + LocalDate.now(VN));
            r1++;

            Row sumRow = s1.createRow(r1++);
            sumRow.createCell(0).setCellValue("Tổng tài sản (VND)");
            Cell totalCell = sumRow.createCell(1);
            totalCell.setCellValue(overview.getTotalAssets().doubleValue());
            totalCell.setCellStyle(vndStyle);
            sumRow.createCell(2).setCellValue("Tổng vốn gốc (VND)");
            Cell costCell = sumRow.createCell(3);
            costCell.setCellValue(overview.getTotalCostBasis().doubleValue());
            costCell.setCellStyle(vndStyle);
            sumRow.createCell(4).setCellValue("Lãi/Lỗ (VND)");
            Cell plCell = sumRow.createCell(5);
            plCell.setCellValue(overview.getProfitLoss().doubleValue());
            plCell.setCellStyle(vndStyle);
            r1++;

            String[] h1 = {"Tên tài sản", "Loại tài sản", "Nơi lưu giữ", "Giá vốn (VND)", "Giá trị hiện tại (VND)", "Lãi/Lỗ (VND)", "Lãi/Lỗ (%)", "Lãi suất (%/năm)", "Ngày đáo hạn"};
            Row hr1 = s1.createRow(r1++);
            for (int i = 0; i < h1.length; i++) {
                Cell c = hr1.createCell(i);
                c.setCellValue(h1[i]);
                c.setCellStyle(headerStyle);
            }
            for (AssetResponse a : assets) {
                Row row = s1.createRow(r1++);
                row.createCell(0).setCellValue(a.getName());
                row.createCell(1).setCellValue(a.getAssetType().getDisplayName());
                row.createCell(2).setCellValue(a.getInstitution() != null ? a.getInstitution() : "");
                Cell cCost = row.createCell(3);
                cCost.setCellValue(a.getCostBasis().doubleValue());
                cCost.setCellStyle(vndStyle);
                Cell cVal = row.createCell(4);
                cVal.setCellValue(a.getCurrentValue().doubleValue());
                cVal.setCellStyle(vndStyle);
                Cell cPl = row.createCell(5);
                cPl.setCellValue(a.getProfitLoss().doubleValue());
                cPl.setCellStyle(vndStyle);
                Cell cPct = row.createCell(6);
                cPct.setCellValue(a.getProfitLossPercent().doubleValue());
                cPct.setCellStyle(pctStyle);
                row.createCell(7).setCellValue(a.getAnnualInterestRate() != null ? a.getAnnualInterestRate().doubleValue() : 0.0);
                row.createCell(8).setCellValue(a.getMaturityDate() != null ? a.getMaturityDate().toString() : "");
            }

            // Sheet 2: Cơ cấu phân bổ
            Sheet s2 = workbook.createSheet("Cơ cấu phân bổ");
            String[] h2 = {"Loại tài sản", "Số lượng mục", "Tổng giá trị (VND)", "Tỷ trọng (%)"};
            Row hr2 = s2.createRow(0);
            for (int i = 0; i < h2.length; i++) {
                Cell c = hr2.createCell(i);
                c.setCellValue(h2[i]);
                c.setCellStyle(headerStyle);
            }
            int r2 = 1;
            for (WealthOverviewResponse.AllocationSlice slice : overview.getByType()) {
                Row row = s2.createRow(r2++);
                String label = slice.getKey();
                try {
                    label = AssetType.valueOf(slice.getKey()).getDisplayName();
                } catch (IllegalArgumentException ignored) {
                }
                row.createCell(0).setCellValue(label);
                row.createCell(1).setCellValue(slice.getCount());
                Cell valCell = row.createCell(2);
                valCell.setCellValue(slice.getValue().doubleValue());
                valCell.setCellStyle(vndStyle);
                Cell pct = row.createCell(3);
                pct.setCellValue(slice.getPercent().doubleValue());
                pct.setCellStyle(pctStyle);
            }

            // Sheet 3: Lịch sử & Snapshot
            Sheet s3 = workbook.createSheet("Lịch sử & Snapshot");
            String[] h3 = {"Năm", "Tháng", "Tổng tài sản (VND)", "Tổng nợ (VND)", "Tài sản ròng (VND)"};
            Row hr3 = s3.createRow(0);
            for (int i = 0; i < h3.length; i++) {
                Cell c = hr3.createCell(i);
                c.setCellValue(h3[i]);
                c.setCellStyle(headerStyle);
            }
            int r3 = 1;
            for (WealthOverviewResponse.NetWorthPoint pt : overview.getHistory()) {
                Row row = s3.createRow(r3++);
                row.createCell(0).setCellValue(pt.getYear());
                row.createCell(1).setCellValue(pt.getMonth());
                Cell c1 = row.createCell(2);
                c1.setCellValue(pt.getTotalAssets().doubleValue());
                c1.setCellStyle(vndStyle);
                Cell c2 = row.createCell(3);
                c2.setCellValue(pt.getTotalLiabilities().doubleValue());
                c2.setCellStyle(vndStyle);
                Cell c3 = row.createCell(4);
                c3.setCellValue(pt.getNetWorth().doubleValue());
                c3.setCellStyle(vndStyle);
            }
            r3++;
            Row txHeader = s3.createRow(r3++);
            String[] hTx = {"Ngày giao dịch", "Loại biến động", "Thay đổi (VND)", "Giá trị sau (VND)", "Ghi chú"};
            for (int i = 0; i < hTx.length; i++) {
                Cell c = txHeader.createCell(i);
                c.setCellValue(hTx[i]);
                c.setCellStyle(headerStyle);
            }
            for (AssetTransaction tx : recentTx) {
                Row row = s3.createRow(r3++);
                row.createCell(0).setCellValue(tx.getTransactionDate() != null ? tx.getTransactionDate().toString() : "");
                row.createCell(1).setCellValue(tx.getType().name());
                Cell d = row.createCell(2);
                d.setCellValue(tx.getAmountDelta().doubleValue());
                d.setCellStyle(vndStyle);
                Cell after = row.createCell(3);
                after.setCellValue(tx.getValueAfter().doubleValue());
                after.setCellStyle(vndStyle);
                row.createCell(4).setCellValue(tx.getNote() != null ? tx.getNote() : "");
            }

            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new WealthException("Xuất file Excel thất bại ròi, bạn thử lại giúp mình nha!");
        }
    }
}
