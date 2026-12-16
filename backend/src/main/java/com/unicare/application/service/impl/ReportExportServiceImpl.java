package com.unicare.application.service.impl;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.unicare.application.dto.response.DashboardReportResponse;
import com.unicare.application.dto.response.DashboardReportResponse.AppointmentPerformance;
import com.unicare.application.dto.response.DashboardReportResponse.Dass21Distribution;
import com.unicare.application.dto.response.DashboardReportResponse.FacultyCountItem;
import com.unicare.application.dto.response.DashboardReportResponse.FacultyDass21Summary;
import com.unicare.application.dto.response.DashboardReportResponse.FacultyInsuranceSummary;
import com.unicare.application.dto.response.DashboardReportResponse.FilterInfo;
import com.unicare.application.dto.response.DashboardReportResponse.HealthInsuranceStats;
import com.unicare.application.dto.response.DashboardReportResponse.LevelBucket;
import com.unicare.application.dto.response.DashboardReportResponse.MonthCountItem;
import com.unicare.application.dto.response.DashboardReportResponse.SpecialistReferrals;
import com.unicare.application.dto.response.DashboardReportResponse.SummaryKpis;
import com.unicare.application.dto.response.ExportedReportFile;
import com.unicare.application.service.DashboardReportService;
import com.unicare.application.service.ReportDateRangeHelper;
import com.unicare.application.service.ReportExportService;
import com.unicare.common.exception.BadRequestException;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Triển khai xuất 4 nhóm Báo cáo Tổng hợp sang Excel và PDF
 */
@Service
@Slf4j
public class ReportExportServiceImpl implements ReportExportService {

    public static final String CONTENT_TYPE_EXCEL = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    public static final String CONTENT_TYPE_PDF = "application/pdf";

    private static final String FORMAT_EXCEL = "excel";
    private static final String FORMAT_XLSX = "xlsx";
    private static final String FORMAT_PDF = "pdf";
    private static final String FONT_REGULAR_PATH = "fonts/arial.ttf";
    private static final String FONT_BOLD_PATH = "fonts/arialbd.ttf";
    private static final DateTimeFormatter EXPORT_TIME_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private static final Color PDF_HEADER_BG = new Color(226, 236, 252);
    private static final Color PDF_SUBHEADER_BG = new Color(241, 245, 249);
    private static final Color PDF_BORDER_COLOR = new Color(203, 213, 225);
    private static final Color PDF_PRIMARY_TEXT = new Color(30, 58, 138);

    private final DashboardReportService dashboardReportService;
    private final Clock clock;

    @Autowired
    public ReportExportServiceImpl(DashboardReportService dashboardReportService) {
        this(dashboardReportService, Clock.system(ReportDateRangeHelper.VIETNAM_ZONE));
    }

    public ReportExportServiceImpl(DashboardReportService dashboardReportService, Clock clock) {
        this.dashboardReportService = dashboardReportService;
        this.clock = clock != null ? clock : Clock.system(ReportDateRangeHelper.VIETNAM_ZONE);
    }

    @Override
    @Transactional(readOnly = true)
    public ExportedReportFile exportDashboardReport(
            String format,
            String periodType,
            Integer year,
            Integer month,
            String semester,
            Integer facultyId) {
        String normalizedFormat = normalizeFormat(format);
        DashboardReportResponse report = dashboardReportService.getDashboardReport(
                periodType,
                year,
                month,
                semester,
                facultyId);

        ReportContext context = buildReportContext(report);
        if (FORMAT_EXCEL.equals(normalizedFormat)) {
            byte[] bytes = generateExcel(report, context);
            return ExportedReportFile.builder()
                    .content(bytes)
                    .filename(context.filePrefix() + ".xlsx")
                    .contentType(CONTENT_TYPE_EXCEL)
                    .build();
        }

        byte[] bytes = generatePdf(report, context);
        return ExportedReportFile.builder()
                .content(bytes)
                .filename(context.filePrefix() + ".pdf")
                .contentType(CONTENT_TYPE_PDF)
                .build();
    }

    private String normalizeFormat(String format) {
        if (format == null || format.isBlank()) {
            throw new BadRequestException("Vui lòng chọn định dạng xuất báo cáo (excel hoặc pdf).");
        }
        String normalized = format.trim().toLowerCase(Locale.ROOT);
        if (FORMAT_EXCEL.equals(normalized) || FORMAT_XLSX.equals(normalized)) {
            return FORMAT_EXCEL;
        }
        if (FORMAT_PDF.equals(normalized)) {
            return FORMAT_PDF;
        }
        throw new BadRequestException("Định dạng xuất báo cáo không hợp lệ (chỉ chấp nhận excel hoặc pdf).");
    }

    private ReportContext buildReportContext(DashboardReportResponse report) {
        FilterInfo filter = report.getFilter();
        String periodLabel = resolvePeriodLabel(filter);
        String scopeLabel = resolveScopeLabel(report, filter);
        String exportedAt = OffsetDateTime.now(clock).format(EXPORT_TIME_FORMAT);
        String filePrefix = buildFilePrefix(filter);
        return new ReportContext(periodLabel, scopeLabel, exportedAt, filePrefix);
    }

    private String resolvePeriodLabel(FilterInfo filter) {
        if (filter == null) {
            return "Tháng hiện tại";
        }
        if (ReportDateRangeHelper.PERIOD_SEMESTER.equalsIgnoreCase(filter.getPeriodType())) {
            int sem = filter.getSemester() != null ? filter.getSemester() : 1;
            int yr = filter.getYear() != null ? filter.getYear() : 0;
            if (sem == 1) {
                return "Học kỳ 1 (năm học " + yr + " - " + (yr + 1) + ")";
            }
            if (sem == 2) {
                return "Học kỳ 2 (năm " + yr + ")";
            }
            return "Học kỳ Hè (năm " + yr + ")";
        }
        int m = filter.getMonth() != null ? filter.getMonth() : 1;
        int y = filter.getYear() != null ? filter.getYear() : 0;
        return String.format("Tháng %02d/%d", m, y);
    }

    private String resolveScopeLabel(DashboardReportResponse report, FilterInfo filter) {
        if (filter == null || filter.getFacultyId() == null) {
            return "Toàn trường";
        }
        Integer facultyId = filter.getFacultyId();
        if (report.getHealthInsuranceStats() != null && report.getHealthInsuranceStats().getByFaculty() != null) {
            for (FacultyInsuranceSummary item : report.getHealthInsuranceStats().getByFaculty()) {
                if (facultyId.equals(item.getFacultyId()) && item.getFacultyName() != null) {
                    return "Khoa " + item.getFacultyName();
                }
            }
        }
        if (report.getDass21Distribution() != null && report.getDass21Distribution().getByFaculty() != null) {
            for (FacultyDass21Summary item : report.getDass21Distribution().getByFaculty()) {
                if (facultyId.equals(item.getFacultyId()) && item.getFacultyName() != null) {
                    return "Khoa " + item.getFacultyName();
                }
            }
        }
        return "Khoa #" + facultyId;
    }

    private String buildFilePrefix(FilterInfo filter) {
        if (filter == null) {
            return "UniCare_BaoCao";
        }
        String periodPart;
        if (ReportDateRangeHelper.PERIOD_SEMESTER.equalsIgnoreCase(filter.getPeriodType())) {
            int sem = filter.getSemester() != null ? filter.getSemester() : 1;
            String semCode = sem == 1 ? "HK1" : (sem == 2 ? "HK2" : "HKHe");
            periodPart = semCode + "_" + (filter.getYear() != null ? filter.getYear() : 0);
        } else {
            int m = filter.getMonth() != null ? filter.getMonth() : 1;
            int y = filter.getYear() != null ? filter.getYear() : 0;
            periodPart = String.format("Thang_%02d_%d", m, y);
        }
        String facultySuffix = filter.getFacultyId() != null ? "_Khoa_" + filter.getFacultyId() : "";
        return "UniCare_BaoCao_" + periodPart + facultySuffix;
    }

    // =========================================================================
    // 1. XUẤT EXCEL (.xlsx - Apache POI) — 5 SHEETS
    // =========================================================================

    private byte[] generateExcel(DashboardReportResponse report, ReportContext context) {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
                ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ExcelStyles styles = new ExcelStyles(workbook);

            writeOverviewSheet(workbook, styles, report.getSummaryKpis(), context);
            writeDass21Sheet(workbook, styles, report.getDass21Distribution());
            writeReferralsSheet(workbook, styles, report.getSpecialistReferrals());
            writeAppointmentPerformanceSheet(workbook, styles, report.getAppointmentPerformance());
            writeInsuranceSheet(workbook, styles, report.getHealthInsuranceStats());

            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Không thể tạo tệp báo cáo Excel.", ex);
        }
    }

    private void writeOverviewSheet(
            XSSFWorkbook workbook,
            ExcelStyles styles,
            SummaryKpis kpis,
            ReportContext context) {
        Sheet sheet = workbook.createSheet("Tong_Quan");
        int rowIdx = 0;

        Row titleRow = sheet.createRow(rowIdx++);
        Cell titleCell = titleRow.createCell(0);
        titleCell.setCellValue("BÁO CÁO TỔNG HỢP UNICARE");
        titleCell.setCellStyle(styles.title);

        rowIdx = writeMetadataRow(sheet, styles, rowIdx, "Kỳ báo cáo:", context.periodLabel());
        rowIdx = writeMetadataRow(sheet, styles, rowIdx, "Phạm vi:", context.scopeLabel());
        rowIdx = writeMetadataRow(sheet, styles, rowIdx, "Thời điểm xuất:", context.exportedAt());
        rowIdx++;

        writeExcelHeaderRow(sheet, styles, rowIdx++, "Chỉ số tổng quan (KPI)", "Giá trị");

        SummaryKpis safe = kpis != null ? kpis : new SummaryKpis();
        rowIdx = writeKpiRow(sheet, styles, rowIdx, "Tổng số sinh viên trong phạm vi", safe.getTotalStudents());
        rowIdx = writeKpiRow(sheet, styles, rowIdx, "Tổng lượt làm test DASS-21", safe.getTotalDass21Tests());
        rowIdx = writeKpiRow(sheet, styles, rowIdx, "Số sinh viên nguy cơ cao (Nặng / Rất nặng)",
                safe.getHighRiskStudentCount());
        rowIdx = writeKpiRow(sheet, styles, rowIdx, "Tổng số lịch hẹn tư vấn", safe.getTotalAppointments());
        rowIdx = writeKpiRow(sheet, styles, rowIdx, "Số lịch hẹn đã hoàn tất", safe.getCompletedAppointments());
        rowIdx = writeKpiRow(sheet, styles, rowIdx, "Tỷ lệ vắng mặt (NO_SHOW)", formatPercent(safe.getNoShowRate()));
        rowIdx = writeKpiRow(sheet, styles, rowIdx, "Tổng phiếu đề xuất khám chuyên sâu",
                safe.getTotalSpecialistReferrals());
        rowIdx = writeKpiRow(sheet, styles, rowIdx, "Tỷ lệ phủ thẻ BHYT",
                formatPercent(safe.getInsuranceCoverageRate()));
        writeKpiRow(sheet, styles, rowIdx, "Số thẻ BHYT sắp hết hạn / đã hết hạn",
                safe.getExpiringOrExpiredInsuranceCount());

        autoSizeSheetColumns(sheet, 2);
    }

    private void writeDass21Sheet(
            XSSFWorkbook workbook,
            ExcelStyles styles,
            Dass21Distribution dass) {
        Sheet sheet = workbook.createSheet("1_Rui_Ro_DASS21");
        int rowIdx = 0;

        rowIdx = writeSectionHeaderRow(sheet, styles, rowIdx, "1A. PHÂN BỐ 5 MỨC ĐỘ RỦI RO TÂM LÝ DASS-21");
        writeExcelHeaderRow(sheet, styles, rowIdx++, "Thang đo", "Mức độ", "Số lượt", "Tỷ lệ (%)");

        Dass21Distribution safe = dass != null ? dass : new Dass21Distribution();
        rowIdx = writeDassScaleRows(sheet, styles, rowIdx, "Trầm cảm", safe.getDepression());
        rowIdx = writeDassScaleRows(sheet, styles, rowIdx, "Lo âu", safe.getAnxiety());
        rowIdx = writeDassScaleRows(sheet, styles, rowIdx, "Căng thẳng", safe.getStress());
        rowIdx++;

        rowIdx = writeSectionHeaderRow(sheet, styles, rowIdx, "1B. PHÂN BỐ MỨC ĐỘ DASS-21 THEO KHOA");
        writeExcelHeaderRow(sheet, styles, rowIdx++,
                "Khoa", "Bình thường", "Nhẹ", "Vừa", "Nặng", "Rất nặng");

        List<FacultyDass21Summary> byFaculty = safeList(safe.getByFaculty());
        if (byFaculty.isEmpty()) {
            writeEmptyExcelRow(sheet, styles, rowIdx, 6);
        } else {
            for (FacultyDass21Summary item : byFaculty) {
                Row row = sheet.createRow(rowIdx++);
                writeStringCell(row, 0, safeText(item.getFacultyName()), styles.data);
                writeLongCell(row, 1, item.getNormal(), styles.number);
                writeLongCell(row, 2, item.getMild(), styles.number);
                writeLongCell(row, 3, item.getModerate(), styles.number);
                writeLongCell(row, 4, item.getSevere(), styles.number);
                writeLongCell(row, 5, item.getExtremelySevere(), styles.number);
            }
        }

        autoSizeSheetColumns(sheet, 6);
    }

    private int writeDassScaleRows(
            Sheet sheet,
            ExcelStyles styles,
            int startRow,
            String scaleName,
            List<LevelBucket> buckets) {
        int rowIdx = startRow;
        List<LevelBucket> safeBuckets = safeList(buckets);
        if (safeBuckets.isEmpty()) {
            Row row = sheet.createRow(rowIdx++);
            writeStringCell(row, 0, scaleName, styles.data);
            writeStringCell(row, 1, "Chưa có dữ liệu", styles.data);
            writeLongCell(row, 2, 0L, styles.number);
            writeStringCell(row, 3, "0.0%", styles.number);
            return rowIdx;
        }
        for (LevelBucket bucket : safeBuckets) {
            Row row = sheet.createRow(rowIdx++);
            writeStringCell(row, 0, scaleName, styles.data);
            writeStringCell(row, 1, safeText(bucket.getLevel()), styles.data);
            writeLongCell(row, 2, bucket.getCount(), styles.number);
            writeStringCell(row, 3, formatPercent(bucket.getPercent()), styles.number);
        }
        return rowIdx;
    }

    private void writeReferralsSheet(
            XSSFWorkbook workbook,
            ExcelStyles styles,
            SpecialistReferrals referrals) {
        Sheet sheet = workbook.createSheet("2_De_Xuat_Kham_Sau");
        SpecialistReferrals safe = referrals != null ? referrals : new SpecialistReferrals();
        int rowIdx = 0;

        rowIdx = writeSectionHeaderRow(sheet, styles, rowIdx, "2. THỐNG KÊ PHIẾU ĐỀ XUẤT KHÁM CHUYÊN SÂU");
        rowIdx = writeKpiRow(sheet, styles, rowIdx, "Tổng số phiếu đề xuất khám chuyên sâu", safe.getTotalCount());
        rowIdx++;

        rowIdx = writeSectionHeaderRow(sheet, styles, rowIdx, "2A. PHÂN BỐ THEO KHOA");
        writeExcelHeaderRow(sheet, styles, rowIdx++, "Khoa", "Số phiếu đề xuất");
        List<FacultyCountItem> byFaculty = safeList(safe.getByFaculty());
        if (byFaculty.isEmpty()) {
            writeEmptyExcelRow(sheet, styles, rowIdx++, 2);
        } else {
            for (FacultyCountItem item : byFaculty) {
                Row row = sheet.createRow(rowIdx++);
                writeStringCell(row, 0, safeText(item.getFacultyName()), styles.data);
                writeLongCell(row, 1, item.getCount(), styles.number);
            }
        }
        rowIdx++;

        rowIdx = writeSectionHeaderRow(sheet, styles, rowIdx, "2B. PHÂN BỐ THEO THÁNG");
        writeExcelHeaderRow(sheet, styles, rowIdx++, "Tháng", "Số phiếu đề xuất");
        List<MonthCountItem> byMonth = safeList(safe.getByMonth());
        if (byMonth.isEmpty()) {
            writeEmptyExcelRow(sheet, styles, rowIdx, 2);
        } else {
            for (MonthCountItem item : byMonth) {
                Row row = sheet.createRow(rowIdx++);
                writeStringCell(row, 0, safeText(item.getLabel()), styles.data);
                writeLongCell(row, 1, item.getCount(), styles.number);
            }
        }

        autoSizeSheetColumns(sheet, 2);
    }

    private void writeAppointmentPerformanceSheet(
            XSSFWorkbook workbook,
            ExcelStyles styles,
            AppointmentPerformance performance) {
        Sheet sheet = workbook.createSheet("3_Hieu_Suat_Lich_Hen");
        AppointmentPerformance safe = performance != null ? performance : new AppointmentPerformance();
        int rowIdx = 0;

        rowIdx = writeSectionHeaderRow(sheet, styles, rowIdx, "3. HIỆU SUẤT LỊCH HẸN TƯ VẤN TÂM LÝ");
        writeExcelHeaderRow(sheet, styles, rowIdx++, "Trạng thái lịch hẹn", "Số lượng", "Tỷ lệ (%)");

        rowIdx = writeAppointmentStatRow(sheet, styles, rowIdx, "Tổng số lịch hẹn", safe.getTotal(),
                safe.getTotal() > 0 ? "100.0%" : "0.0%");
        rowIdx = writeAppointmentStatRow(sheet, styles, rowIdx, "Đã xác nhận (CONFIRMED)", safe.getConfirmed(), "—");
        rowIdx = writeAppointmentStatRow(sheet, styles, rowIdx, "Hoàn tất (COMPLETED)", safe.getCompleted(),
                formatPercent(safe.getCompletedRate()));
        rowIdx = writeAppointmentStatRow(sheet, styles, rowIdx, "Đã hủy (CANCELED)", safe.getCanceled(),
                formatPercent(safe.getCanceledRate()));
        writeAppointmentStatRow(sheet, styles, rowIdx, "Vắng mặt (NO_SHOW)", safe.getNoShow(),
                formatPercent(safe.getNoShowRate()));

        autoSizeSheetColumns(sheet, 3);
    }

    private int writeAppointmentStatRow(
            Sheet sheet,
            ExcelStyles styles,
            int rowIdx,
            String label,
            long count,
            String rateText) {
        Row row = sheet.createRow(rowIdx);
        writeStringCell(row, 0, label, styles.data);
        writeLongCell(row, 1, count, styles.number);
        writeStringCell(row, 2, rateText, styles.number);
        return rowIdx + 1;
    }

    private void writeInsuranceSheet(
            XSSFWorkbook workbook,
            ExcelStyles styles,
            HealthInsuranceStats insurance) {
        Sheet sheet = workbook.createSheet("4_Tinh_Trang_BHYT");
        HealthInsuranceStats safe = insurance != null ? insurance : new HealthInsuranceStats();
        int rowIdx = 0;

        rowIdx = writeSectionHeaderRow(sheet, styles, rowIdx, "4A. TỔNG HỢP TÌNH TRẠNG THẺ BHYT");
        writeExcelHeaderRow(sheet, styles, rowIdx++, "Chỉ tiêu BHYT", "Số sinh viên");
        rowIdx = writeKpiRow(sheet, styles, rowIdx, "Đã khai báo thẻ BHYT", safe.getDeclaredCount());
        rowIdx = writeKpiRow(sheet, styles, rowIdx, "Chưa khai báo thẻ BHYT", safe.getUndeclaredCount());
        rowIdx = writeKpiRow(sheet, styles, rowIdx, "Đang còn hiệu lực (>= 30 ngày)", safe.getActiveCount());
        rowIdx = writeKpiRow(sheet, styles, rowIdx, "Sắp hết hạn (< 30 ngày)", safe.getExpiringSoonCount());
        rowIdx = writeKpiRow(sheet, styles, rowIdx, "Đã hết hạn", safe.getExpiredCount());
        rowIdx++;

        rowIdx = writeSectionHeaderRow(sheet, styles, rowIdx, "4B. CHI TIẾT THẺ BHYT THEO KHOA");
        writeExcelHeaderRow(sheet, styles, rowIdx++,
                "Khoa", "Tổng sinh viên", "Đã khai báo", "Sắp hết hạn", "Đã hết hạn");

        List<FacultyInsuranceSummary> byFaculty = safeList(safe.getByFaculty());
        if (byFaculty.isEmpty()) {
            writeEmptyExcelRow(sheet, styles, rowIdx, 5);
        } else {
            for (FacultyInsuranceSummary item : byFaculty) {
                Row row = sheet.createRow(rowIdx++);
                writeStringCell(row, 0, safeText(item.getFacultyName()), styles.data);
                writeLongCell(row, 1, item.getTotalStudents(), styles.number);
                writeLongCell(row, 2, item.getDeclaredCount(), styles.number);
                writeLongCell(row, 3, item.getExpiringSoonCount(), styles.number);
                writeLongCell(row, 4, item.getExpiredCount(), styles.number);
            }
        }

        autoSizeSheetColumns(sheet, 5);
    }

    private int writeMetadataRow(Sheet sheet, ExcelStyles styles, int rowIdx, String key, String value) {
        Row row = sheet.createRow(rowIdx);
        writeStringCell(row, 0, key, styles.metaLabel);
        writeStringCell(row, 1, safeText(value), styles.metaValue);
        return rowIdx + 1;
    }

    private int writeSectionHeaderRow(Sheet sheet, ExcelStyles styles, int rowIdx, String title) {
        Row row = sheet.createRow(rowIdx);
        writeStringCell(row, 0, title, styles.sectionTitle);
        return rowIdx + 1;
    }

    private void writeExcelHeaderRow(Sheet sheet, ExcelStyles styles, int rowIdx, String... headers) {
        Row row = sheet.createRow(rowIdx);
        for (int i = 0; i < headers.length; i++) {
            writeStringCell(row, i, headers[i], styles.tableHeader);
        }
    }

    private int writeKpiRow(Sheet sheet, ExcelStyles styles, int rowIdx, String label, long value) {
        Row row = sheet.createRow(rowIdx);
        writeStringCell(row, 0, label, styles.data);
        writeLongCell(row, 1, value, styles.number);
        return rowIdx + 1;
    }

    private int writeKpiRow(Sheet sheet, ExcelStyles styles, int rowIdx, String label, String value) {
        Row row = sheet.createRow(rowIdx);
        writeStringCell(row, 0, label, styles.data);
        writeStringCell(row, 1, value, styles.number);
        return rowIdx + 1;
    }

    private void writeEmptyExcelRow(Sheet sheet, ExcelStyles styles, int rowIdx, int colCount) {
        Row row = sheet.createRow(rowIdx);
        writeStringCell(row, 0, "Chưa có dữ liệu trong kỳ báo cáo.", styles.data);
        for (int i = 1; i < colCount; i++) {
            writeStringCell(row, i, "", styles.data);
        }
    }

    private void writeStringCell(Row row, int colIdx, String value, CellStyle style) {
        Cell cell = row.createCell(colIdx);
        cell.setCellValue(value);
        cell.setCellStyle(style);
    }

    private void writeLongCell(Row row, int colIdx, long value, CellStyle style) {
        Cell cell = row.createCell(colIdx);
        cell.setCellValue(value);
        cell.setCellStyle(style);
    }

    private void autoSizeSheetColumns(Sheet sheet, int columnCount) {
        for (int i = 0; i < columnCount; i++) {
            sheet.autoSizeColumn(i);
            int width = sheet.getColumnWidth(i) + 512;
            int minWidth = 3500;
            int maxWidth = 14000;
            sheet.setColumnWidth(i, Math.max(minWidth, Math.min(width, maxWidth)));
        }
    }

    // =========================================================================
    // 2. XUẤT PDF (.pdf - OpenPDF + Font Unicode tiếng Việt nhúng classpath)
    // =========================================================================

    private byte[] generatePdf(DashboardReportResponse report, ReportContext context) {
        PdfFonts fonts = loadPdfFonts();
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document document = new Document(PageSize.A4, 36, 36, 36, 36);
            try {
                PdfWriter.getInstance(document, out);
                document.open();

                addPdfHeader(document, fonts, context);
                addPdfKpiTable(document, fonts, report.getSummaryKpis());
                addPdfDass21Section(document, fonts, report.getDass21Distribution());
                addPdfReferralsSection(document, fonts, report.getSpecialistReferrals());
                addPdfAppointmentsSection(document, fonts, report.getAppointmentPerformance());
                addPdfInsuranceSection(document, fonts, report.getHealthInsuranceStats());
            } finally {
                if (document.isOpen()) {
                    document.close();
                }
            }
            return out.toByteArray();
        } catch (DocumentException | IOException ex) {
            throw new IllegalStateException("Không thể tạo tệp báo cáo PDF.", ex);
        }
    }

    private PdfFonts loadPdfFonts() {
        BaseFont regular = loadBaseFont(FONT_REGULAR_PATH, BaseFont.HELVETICA);
        BaseFont bold = loadBaseFont(FONT_BOLD_PATH, BaseFont.HELVETICA_BOLD);
        return new PdfFonts(regular, bold);
    }

    private BaseFont loadBaseFont(String classpathLocation, String fallbackName) {
        ClassPathResource resource = new ClassPathResource(classpathLocation);
        if (resource.exists()) {
            try (InputStream is = resource.getInputStream()) {
                byte[] fontBytes = is.readAllBytes();
                return BaseFont.createFont(
                        classpathLocation,
                        BaseFont.IDENTITY_H,
                        BaseFont.EMBEDDED,
                        true,
                        fontBytes,
                        null);
            } catch (Exception ex) {
                log.warn("Không thể nạp font Unicode '{}', dùng font dự phòng {}: {}",
                        classpathLocation, fallbackName, ex.getMessage());
            }
        }
        try {
            return BaseFont.createFont(fallbackName, BaseFont.CP1252, BaseFont.NOT_EMBEDDED);
        } catch (Exception ex) {
            throw new IllegalStateException("Không thể khởi tạo font PDF dự phòng.", ex);
        }
    }

    private void addPdfHeader(Document document, PdfFonts fonts, ReportContext context) throws DocumentException {
        Paragraph mainTitle = new Paragraph(
                "BÁO CÁO TỔNG HỢP SỨC KHỎE TINH THẦN & BHYT",
                fonts.mainTitle);
        mainTitle.setAlignment(Element.ALIGN_CENTER);
        mainTitle.setSpacingAfter(10f);
        document.add(mainTitle);

        Paragraph meta = new Paragraph(
                "Kỳ báo cáo: " + context.periodLabel()
                        + "   |   Phạm vi: " + context.scopeLabel()
                        + "\nThời điểm xuất: " + context.exportedAt(),
                fonts.meta);
        meta.setAlignment(Element.ALIGN_CENTER);
        meta.setSpacingAfter(14f);
        document.add(meta);
    }

    private void addPdfKpiTable(Document document, PdfFonts fonts, SummaryKpis kpis) throws DocumentException {
        addPdfSectionTitle(document, fonts, "CHỈ SỐ TỔNG QUAN (KPI)");
        SummaryKpis safe = kpis != null ? kpis : new SummaryKpis();

        PdfPTable table = createPdfTable(new float[] { 3.4f, 1.4f });
        addPdfTableHeaders(table, fonts, "Chỉ tiêu", "Giá trị");
        addPdfKeyValueRow(table, fonts, "Tổng số sinh viên trong phạm vi", String.valueOf(safe.getTotalStudents()));
        addPdfKeyValueRow(table, fonts, "Tổng lượt làm test DASS-21", String.valueOf(safe.getTotalDass21Tests()));
        addPdfKeyValueRow(table, fonts, "Số sinh viên nguy cơ cao (Nặng / Rất nặng)",
                String.valueOf(safe.getHighRiskStudentCount()));
        addPdfKeyValueRow(table, fonts, "Tổng lịch hẹn / Đã hoàn tất",
                safe.getTotalAppointments() + " / " + safe.getCompletedAppointments());
        addPdfKeyValueRow(table, fonts, "Tỷ lệ vắng mặt (NO_SHOW)", formatPercent(safe.getNoShowRate()));
        addPdfKeyValueRow(table, fonts, "Tổng phiếu đề xuất khám chuyên sâu",
                String.valueOf(safe.getTotalSpecialistReferrals()));
        addPdfKeyValueRow(table, fonts, "Tỷ lệ phủ BHYT / Thẻ sắp hoặc đã hết hạn",
                formatPercent(safe.getInsuranceCoverageRate()) + " (" + safe.getExpiringOrExpiredInsuranceCount()
                        + " thẻ)");

        document.add(table);
    }

    private void addPdfDass21Section(Document document, PdfFonts fonts, Dass21Distribution dass)
            throws DocumentException {
        addPdfSectionTitle(document, fonts, "I. PHÂN BỐ RỦI RO TÂM LÝ DASS-21");
        Dass21Distribution safe = dass != null ? dass : new Dass21Distribution();

        PdfPTable scaleTable = createPdfTable(new float[] { 1.5f, 1.5f, 1f, 1f });
        addPdfTableHeaders(scaleTable, fonts, "Thang đo", "Mức độ", "Số lượt", "Tỷ lệ");
        addPdfDassRows(scaleTable, fonts, "Trầm cảm", safe.getDepression());
        addPdfDassRows(scaleTable, fonts, "Lo âu", safe.getAnxiety());
        addPdfDassRows(scaleTable, fonts, "Căng thẳng", safe.getStress());
        document.add(scaleTable);

        PdfPTable facultyTable = createPdfTable(new float[] { 2.2f, 0.9f, 0.8f, 0.8f, 0.8f, 0.9f });
        facultyTable.setSpacingBefore(8f);
        addPdfTableHeaders(facultyTable, fonts, "Khoa", "Bình thường", "Nhẹ", "Vừa", "Nặng", "Rất nặng");

        List<FacultyDass21Summary> byFaculty = safeList(safe.getByFaculty());
        if (byFaculty.isEmpty()) {
            addPdfEmptyRow(facultyTable, fonts, 6);
        } else {
            for (FacultyDass21Summary item : byFaculty) {
                facultyTable.addCell(createBodyCell(safeText(item.getFacultyName()), fonts, Element.ALIGN_LEFT));
                facultyTable.addCell(createBodyCell(String.valueOf(item.getNormal()), fonts, Element.ALIGN_RIGHT));
                facultyTable.addCell(createBodyCell(String.valueOf(item.getMild()), fonts, Element.ALIGN_RIGHT));
                facultyTable.addCell(createBodyCell(String.valueOf(item.getModerate()), fonts, Element.ALIGN_RIGHT));
                facultyTable.addCell(createBodyCell(String.valueOf(item.getSevere()), fonts, Element.ALIGN_RIGHT));
                facultyTable
                        .addCell(createBodyCell(String.valueOf(item.getExtremelySevere()), fonts, Element.ALIGN_RIGHT));
            }
        }
        document.add(facultyTable);
    }

    private void addPdfDassRows(PdfPTable table, PdfFonts fonts, String scaleName, List<LevelBucket> buckets) {
        List<LevelBucket> safeBuckets = safeList(buckets);
        if (safeBuckets.isEmpty()) {
            table.addCell(createBodyCell(scaleName, fonts, Element.ALIGN_LEFT));
            table.addCell(createBodyCell("Chưa có dữ liệu", fonts, Element.ALIGN_LEFT));
            table.addCell(createBodyCell("0", fonts, Element.ALIGN_RIGHT));
            table.addCell(createBodyCell("0.0%", fonts, Element.ALIGN_RIGHT));
            return;
        }
        for (LevelBucket bucket : safeBuckets) {
            table.addCell(createBodyCell(scaleName, fonts, Element.ALIGN_LEFT));
            table.addCell(createBodyCell(safeText(bucket.getLevel()), fonts, Element.ALIGN_LEFT));
            table.addCell(createBodyCell(String.valueOf(bucket.getCount()), fonts, Element.ALIGN_RIGHT));
            table.addCell(createBodyCell(formatPercent(bucket.getPercent()), fonts, Element.ALIGN_RIGHT));
        }
    }

    private void addPdfReferralsSection(Document document, PdfFonts fonts, SpecialistReferrals referrals)
            throws DocumentException {
        addPdfSectionTitle(document, fonts, "II. THỐNG KÊ ĐỀ XUẤT KHÁM CHUYÊN SÂU");
        SpecialistReferrals safe = referrals != null ? referrals : new SpecialistReferrals();

        Paragraph totalNote = new Paragraph(
                "Tổng số phiếu đề xuất khám chuyên sâu trong kỳ: " + safe.getTotalCount(),
                fonts.body);
        totalNote.setSpacingAfter(6f);
        document.add(totalNote);

        PdfPTable facultyTable = createPdfTable(new float[] { 3.4f, 1.4f });
        addPdfTableHeaders(facultyTable, fonts, "Thống kê theo Khoa", "Số phiếu");
        List<FacultyCountItem> byFaculty = safeList(safe.getByFaculty());
        if (byFaculty.isEmpty()) {
            addPdfEmptyRow(facultyTable, fonts, 2);
        } else {
            for (FacultyCountItem item : byFaculty) {
                addPdfKeyValueRow(facultyTable, fonts, safeText(item.getFacultyName()),
                        String.valueOf(item.getCount()));
            }
        }
        document.add(facultyTable);

        PdfPTable monthTable = createPdfTable(new float[] { 3.4f, 1.4f });
        monthTable.setSpacingBefore(8f);
        addPdfTableHeaders(monthTable, fonts, "Thống kê theo Tháng", "Số phiếu");
        List<MonthCountItem> byMonth = safeList(safe.getByMonth());
        if (byMonth.isEmpty()) {
            addPdfEmptyRow(monthTable, fonts, 2);
        } else {
            for (MonthCountItem item : byMonth) {
                addPdfKeyValueRow(monthTable, fonts, safeText(item.getLabel()), String.valueOf(item.getCount()));
            }
        }
        document.add(monthTable);
    }

    private void addPdfAppointmentsSection(Document document, PdfFonts fonts, AppointmentPerformance performance)
            throws DocumentException {
        addPdfSectionTitle(document, fonts, "III. HIỆU SUẤT LỊCH HẸN & TỶ LỆ VẮNG MẶT (NO_SHOW)");
        AppointmentPerformance safe = performance != null ? performance : new AppointmentPerformance();

        PdfPTable table = createPdfTable(new float[] { 2.8f, 1f, 1f });
        addPdfTableHeaders(table, fonts, "Trạng thái lịch hẹn", "Số lượng", "Tỷ lệ");
        addPdfTripleRow(table, fonts, "Tổng số lịch hẹn", String.valueOf(safe.getTotal()),
                safe.getTotal() > 0 ? "100.0%" : "0.0%");
        addPdfTripleRow(table, fonts, "Đã xác nhận (CONFIRMED)", String.valueOf(safe.getConfirmed()), "—");
        addPdfTripleRow(table, fonts, "Hoàn tất (COMPLETED)", String.valueOf(safe.getCompleted()),
                formatPercent(safe.getCompletedRate()));
        addPdfTripleRow(table, fonts, "Đã hủy (CANCELED)", String.valueOf(safe.getCanceled()),
                formatPercent(safe.getCanceledRate()));
        addPdfTripleRow(table, fonts, "Vắng mặt (NO_SHOW)", String.valueOf(safe.getNoShow()),
                formatPercent(safe.getNoShowRate()));

        document.add(table);
    }

    private void addPdfInsuranceSection(Document document, PdfFonts fonts, HealthInsuranceStats insurance)
            throws DocumentException {
        addPdfSectionTitle(document, fonts, "IV. TÌNH TRẠNG KHAI BÁO & HẠN THẺ BHYT");
        HealthInsuranceStats safe = insurance != null ? insurance : new HealthInsuranceStats();

        PdfPTable summaryTable = createPdfTable(new float[] { 3.4f, 1.4f });
        addPdfTableHeaders(summaryTable, fonts, "Chỉ tiêu thẻ BHYT", "Số sinh viên");
        addPdfKeyValueRow(summaryTable, fonts, "Đã khai báo thẻ BHYT", String.valueOf(safe.getDeclaredCount()));
        addPdfKeyValueRow(summaryTable, fonts, "Chưa khai báo thẻ BHYT", String.valueOf(safe.getUndeclaredCount()));
        addPdfKeyValueRow(summaryTable, fonts, "Đang còn hiệu lực (>= 30 ngày)", String.valueOf(safe.getActiveCount()));
        addPdfKeyValueRow(summaryTable, fonts, "Sắp hết hạn (< 30 ngày)", String.valueOf(safe.getExpiringSoonCount()));
        addPdfKeyValueRow(summaryTable, fonts, "Đã hết hạn", String.valueOf(safe.getExpiredCount()));
        document.add(summaryTable);

        PdfPTable facultyTable = createPdfTable(new float[] { 2.2f, 0.9f, 0.9f, 0.9f, 0.9f });
        facultyTable.setSpacingBefore(8f);
        addPdfTableHeaders(facultyTable, fonts, "Khoa", "Tổng SV", "Đã khai báo", "Sắp hết hạn", "Đã hết hạn");
        List<FacultyInsuranceSummary> byFaculty = safeList(safe.getByFaculty());
        if (byFaculty.isEmpty()) {
            addPdfEmptyRow(facultyTable, fonts, 5);
        } else {
            for (FacultyInsuranceSummary item : byFaculty) {
                facultyTable.addCell(createBodyCell(safeText(item.getFacultyName()), fonts, Element.ALIGN_LEFT));
                facultyTable
                        .addCell(createBodyCell(String.valueOf(item.getTotalStudents()), fonts, Element.ALIGN_RIGHT));
                facultyTable
                        .addCell(createBodyCell(String.valueOf(item.getDeclaredCount()), fonts, Element.ALIGN_RIGHT));
                facultyTable.addCell(
                        createBodyCell(String.valueOf(item.getExpiringSoonCount()), fonts, Element.ALIGN_RIGHT));
                facultyTable
                        .addCell(createBodyCell(String.valueOf(item.getExpiredCount()), fonts, Element.ALIGN_RIGHT));
            }
        }
        document.add(facultyTable);
    }

    private void addPdfSectionTitle(Document document, PdfFonts fonts, String title) throws DocumentException {
        Paragraph p = new Paragraph(title, fonts.sectionTitle);
        p.setSpacingBefore(12f);
        p.setSpacingAfter(6f);
        document.add(p);
    }

    private PdfPTable createPdfTable(float[] widths) throws DocumentException {
        PdfPTable table = new PdfPTable(widths.length);
        table.setWidthPercentage(100f);
        table.setWidths(widths);
        return table;
    }

    private void addPdfTableHeaders(PdfPTable table, PdfFonts fonts, String... headers) {
        for (int i = 0; i < headers.length; i++) {
            PdfPCell cell = new PdfPCell(new Phrase(headers[i], fonts.tableHeader));
            cell.setBackgroundColor(PDF_HEADER_BG);
            cell.setBorderColor(PDF_BORDER_COLOR);
            cell.setPadding(6f);
            cell.setHorizontalAlignment(i == 0 ? Element.ALIGN_LEFT : Element.ALIGN_RIGHT);
            cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
            table.addCell(cell);
        }
    }

    private void addPdfKeyValueRow(PdfPTable table, PdfFonts fonts, String key, String value) {
        table.addCell(createBodyCell(key, fonts, Element.ALIGN_LEFT));
        table.addCell(createBodyCell(value, fonts, Element.ALIGN_RIGHT));
    }

    private void addPdfTripleRow(PdfPTable table, PdfFonts fonts, String col1, String col2, String col3) {
        table.addCell(createBodyCell(col1, fonts, Element.ALIGN_LEFT));
        table.addCell(createBodyCell(col2, fonts, Element.ALIGN_RIGHT));
        table.addCell(createBodyCell(col3, fonts, Element.ALIGN_RIGHT));
    }

    private void addPdfEmptyRow(PdfPTable table, PdfFonts fonts, int colSpan) {
        PdfPCell cell = new PdfPCell(new Phrase("Chưa có dữ liệu trong kỳ báo cáo.", fonts.body));
        cell.setColspan(colSpan);
        cell.setBorderColor(PDF_BORDER_COLOR);
        cell.setBackgroundColor(PDF_SUBHEADER_BG);
        cell.setPadding(6f);
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        table.addCell(cell);
    }

    private PdfPCell createBodyCell(String text, PdfFonts fonts, int alignment) {
        PdfPCell cell = new PdfPCell(new Phrase(text, fonts.body));
        cell.setBorderColor(PDF_BORDER_COLOR);
        cell.setPadding(5f);
        cell.setHorizontalAlignment(alignment);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        return cell;
    }

    private <T> List<T> safeList(List<T> list) {
        return list != null ? list : Collections.emptyList();
    }

    private String safeText(String text) {
        return (text != null && !text.isBlank()) ? text.trim() : "—";
    }

    private String formatPercent(double value) {
        return String.format(Locale.US, "%.1f%%", value);
    }

    private record ReportContext(
            String periodLabel,
            String scopeLabel,
            String exportedAt,
            String filePrefix) {
    }

    private static final class ExcelStyles {
        private final CellStyle title;
        private final CellStyle metaLabel;
        private final CellStyle metaValue;
        private final CellStyle sectionTitle;
        private final CellStyle tableHeader;
        private final CellStyle data;
        private final CellStyle number;

        private ExcelStyles(XSSFWorkbook workbook) {
            Font titleFont = workbook.createFont();
            titleFont.setBold(true);
            titleFont.setFontHeightInPoints((short) 13);
            titleFont.setColor(IndexedColors.DARK_BLUE.getIndex());

            this.title = workbook.createCellStyle();
            this.title.setFont(titleFont);

            Font boldFont = workbook.createFont();
            boldFont.setBold(true);
            boldFont.setFontHeightInPoints((short) 10);

            Font normalFont = workbook.createFont();
            normalFont.setFontHeightInPoints((short) 10);

            this.metaLabel = workbook.createCellStyle();
            this.metaLabel.setFont(boldFont);

            this.metaValue = workbook.createCellStyle();
            this.metaValue.setFont(normalFont);

            this.sectionTitle = workbook.createCellStyle();
            this.sectionTitle.setFont(titleFont);

            this.tableHeader = workbook.createCellStyle();
            this.tableHeader.setFont(boldFont);
            this.tableHeader.setFillForegroundColor(IndexedColors.PALE_BLUE.getIndex());
            this.tableHeader.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            this.tableHeader.setAlignment(HorizontalAlignment.CENTER);
            this.tableHeader.setVerticalAlignment(VerticalAlignment.CENTER);
            applyThinBorders(this.tableHeader);

            this.data = workbook.createCellStyle();
            this.data.setFont(normalFont);
            this.data.setVerticalAlignment(VerticalAlignment.CENTER);
            applyThinBorders(this.data);

            this.number = workbook.createCellStyle();
            this.number.setFont(normalFont);
            this.number.setAlignment(HorizontalAlignment.RIGHT);
            this.number.setVerticalAlignment(VerticalAlignment.CENTER);
            applyThinBorders(this.number);
        }

        private void applyThinBorders(CellStyle style) {
            style.setBorderTop(BorderStyle.THIN);
            style.setBorderBottom(BorderStyle.THIN);
            style.setBorderLeft(BorderStyle.THIN);
            style.setBorderRight(BorderStyle.THIN);
        }
    }

    private static final class PdfFonts {
        private final com.lowagie.text.Font mainTitle;
        private final com.lowagie.text.Font meta;
        private final com.lowagie.text.Font sectionTitle;
        private final com.lowagie.text.Font tableHeader;
        private final com.lowagie.text.Font body;

        private PdfFonts(BaseFont regular, BaseFont bold) {
            this.mainTitle = new com.lowagie.text.Font(bold, 14, com.lowagie.text.Font.NORMAL, Color.BLACK);
            this.meta = new com.lowagie.text.Font(regular, 9.5f, com.lowagie.text.Font.NORMAL, Color.DARK_GRAY);
            this.sectionTitle = new com.lowagie.text.Font(bold, 11, com.lowagie.text.Font.NORMAL, PDF_PRIMARY_TEXT);
            this.tableHeader = new com.lowagie.text.Font(bold, 9.5f, com.lowagie.text.Font.NORMAL, Color.BLACK);
            this.body = new com.lowagie.text.Font(regular, 9.5f, com.lowagie.text.Font.NORMAL, Color.BLACK);
        }
    }
}
