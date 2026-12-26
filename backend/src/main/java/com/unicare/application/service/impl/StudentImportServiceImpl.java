package com.unicare.application.service.impl;

import com.unicare.application.dto.ImportStudentRowDto;
import com.unicare.application.dto.response.ImportStudentsPreviewResponse;
import com.unicare.application.dto.response.ImportStudentsResultResponse;
import com.unicare.application.service.StudentImportService;
import com.unicare.common.exception.BadRequestException;
import com.unicare.common.exception.DuplicateResourceException;
import com.unicare.common.exception.ResourceNotFoundException;
import com.unicare.domain.entity.AcademicClass;
import com.unicare.domain.entity.Faculty;
import com.unicare.domain.entity.Student;
import com.unicare.domain.entity.User;
import com.unicare.domain.enums.Role;
import com.unicare.domain.enums.UserStatus;
import com.unicare.domain.repository.AcademicClassRepository;
import com.unicare.domain.repository.FacultyRepository;
import com.unicare.domain.repository.StudentRepository;
import com.unicare.domain.repository.UserRepository;
import org.apache.poi.ooxml.POIXMLException;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormat;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Triển khai Import danh sách sinh viên từ file Excel (.xlsx) bằng Apache POI.
 * Mỗi dòng dữ liệu được validate và thực thi trong transaction riêng biệt (REQUIRES_NEW)
 * để dòng lỗi không làm rollback các dòng hợp lệ khác.
 */
@Service
public class StudentImportServiceImpl implements StudentImportService {

    public static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private static final int MAX_STUDENT_CODE_LENGTH = 10;
    private static final int MAX_FULL_NAME_LENGTH = 100;
    private static final int MAX_EMAIL_LENGTH = 100;
    private static final int MAX_PHONE_LENGTH = 15;
    private static final int MAX_CLASS_CODE_LENGTH = 10;
    private static final int MAX_FACULTY_CODE_LENGTH = 10;
    private static final int MAX_GENDER_LENGTH = 10;
    private static final int REQUIRED_BASE_COLUMN_COUNT = 7;
    private static final int COLUMN_COUNT = 8;
    private static final int FACULTY_CODE_COL_INDEX = 7;
    private static final int UIT_COHORT_BASE_YEAR = 2005;

    private static final Pattern WHITESPACE_PATTERN = Pattern.compile("\\s");

    private static final List<DateTimeFormatter> DOB_FORMATTERS = List.of(
            DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT),
            DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT),
            DateTimeFormatter.ofPattern("d/M/uuuu").withResolverStyle(ResolverStyle.STRICT),
            DateTimeFormatter.ofPattern("uuuu/MM/dd").withResolverStyle(ResolverStyle.STRICT)
    );

    private static final String[] TEMPLATE_HEADERS = {
            "MSSV", "Họ tên", "Email", "SĐT", "Mã lớp", "Ngày sinh", "Giới tính", "Mã khoa"
    };
    private static final int[] TEMPLATE_COLUMN_WIDTHS = {
            16, 28, 30, 18, 16, 16, 14, 16
    };

    private final UserRepository userRepository;
    private final StudentRepository studentRepository;
    private final AcademicClassRepository academicClassRepository;
    private final FacultyRepository facultyRepository;
    private final PasswordEncoder passwordEncoder;
    private final TransactionTemplate requiresNewTransactionTemplate;
    private final Clock clock;
    private final String defaultInitialCredential;

    @Autowired
    public StudentImportServiceImpl(
            UserRepository userRepository,
            StudentRepository studentRepository,
            AcademicClassRepository academicClassRepository,
            FacultyRepository facultyRepository,
            PasswordEncoder passwordEncoder,
            PlatformTransactionManager transactionManager,
            @Value("${app.user.default-initial-credential:${USER_DEFAULT_PASSWORD:}}") String defaultInitialCredential
    ) {
        this(
                userRepository,
                studentRepository,
                academicClassRepository,
                facultyRepository,
                passwordEncoder,
                buildRequiresNewTemplate(transactionManager),
                Clock.system(VIETNAM_ZONE),
                defaultInitialCredential
        );
    }

    public StudentImportServiceImpl(
            UserRepository userRepository,
            StudentRepository studentRepository,
            AcademicClassRepository academicClassRepository,
            PasswordEncoder passwordEncoder,
            TransactionTemplate requiresNewTransactionTemplate,
            Clock clock
    ) {
        this(
                userRepository,
                studentRepository,
                academicClassRepository,
                null,
                passwordEncoder,
                requiresNewTransactionTemplate,
                clock,
                ""
        );
    }

    public StudentImportServiceImpl(
            UserRepository userRepository,
            StudentRepository studentRepository,
            AcademicClassRepository academicClassRepository,
            PasswordEncoder passwordEncoder,
            TransactionTemplate requiresNewTransactionTemplate,
            Clock clock,
            String defaultInitialCredential
    ) {
        this(
                userRepository,
                studentRepository,
                academicClassRepository,
                null,
                passwordEncoder,
                requiresNewTransactionTemplate,
                clock,
                defaultInitialCredential
        );
    }

    public StudentImportServiceImpl(
            UserRepository userRepository,
            StudentRepository studentRepository,
            AcademicClassRepository academicClassRepository,
            FacultyRepository facultyRepository,
            PasswordEncoder passwordEncoder,
            TransactionTemplate requiresNewTransactionTemplate,
            Clock clock,
            String defaultInitialCredential
    ) {
        this.userRepository = userRepository;
        this.studentRepository = studentRepository;
        this.academicClassRepository = academicClassRepository;
        this.facultyRepository = facultyRepository;
        this.passwordEncoder = passwordEncoder;
        this.requiresNewTransactionTemplate = requiresNewTransactionTemplate;
        this.clock = clock != null ? clock : Clock.system(VIETNAM_ZONE);
        this.defaultInitialCredential = defaultInitialCredential != null ? defaultInitialCredential.trim() : "";
    }

    private static TransactionTemplate buildRequiresNewTemplate(PlatformTransactionManager transactionManager) {
        if (transactionManager == null) {
            return null;
        }
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        return template;
    }

    @Override
    public ImportStudentsResultResponse importStudentsFromExcel(MultipartFile file) {
        validateUploadedFile(file);

        DataFormatter formatter = new DataFormatter(Locale.ROOT);
        int totalRows = 0;
        int successCount = 0;
        int errorCount = 0;
        List<ImportStudentsResultResponse.RowError> errors = new ArrayList<>();
        Set<String> seenStudentCodesInFile = new HashSet<>();
        Set<String> seenEmailsInFile = new HashSet<>();

        try (InputStream inputStream = file.getInputStream();
             XSSFWorkbook workbook = new XSSFWorkbook(inputStream)) {

            if (workbook.getNumberOfSheets() == 0) {
                throw new BadRequestException("File Excel không có sheet dữ liệu nào");
            }

            Sheet sheet = workbook.getSheetAt(0);
            if (sheet == null) {
                throw new BadRequestException("File Excel không có dữ liệu");
            }

            validateHeaderRow(sheet.getRow(0), formatter);

            int lastRowNum = sheet.getLastRowNum();
            for (int rowIdx = 1; rowIdx <= lastRowNum; rowIdx++) {
                Row row = sheet.getRow(rowIdx);
                if (row == null || isRowCompletelyBlank(row, formatter)) {
                    continue;
                }

                totalRows++;
                int excelRowNumber = rowIdx + 1;
                String rawStudentCode = readCellText(row.getCell(0), formatter);

                try {
                    ImportedRowIdentity imported = executeInNewTransaction(() ->
                            processSingleRow(row, formatter, seenStudentCodesInFile, seenEmailsInFile)
                    );
                    if (imported != null) {
                        seenStudentCodesInFile.add(imported.studentCode().toUpperCase(Locale.ROOT));
                        if (imported.email() != null) {
                            seenEmailsInFile.add(imported.email());
                        }
                    }
                    successCount++;
                } catch (Exception ex) {
                    errorCount++;
                    errors.add(ImportStudentsResultResponse.RowError.builder()
                            .rowNumber(excelRowNumber)
                            .studentCode(rawStudentCode.isEmpty() ? null : rawStudentCode)
                            .reason(resolveErrorReason(ex))
                            .build());
                }
            }
        } catch (BadRequestException ex) {
            throw ex;
        } catch (IOException | POIXMLException | IllegalArgumentException ex) {
            throw new BadRequestException("File tải lên không phải định dạng Excel (.xlsx) hợp lệ");
        }

        return ImportStudentsResultResponse.builder()
                .totalRows(totalRows)
                .successCount(successCount)
                .errorCount(errorCount)
                .errors(errors)
                .build();
    }

    @Override
    public ImportStudentsPreviewResponse previewStudentsFromExcel(MultipartFile file) {
        validateUploadedFile(file);

        DataFormatter formatter = new DataFormatter(Locale.ROOT);
        List<ImportStudentRowDto> previewRows = new ArrayList<>();
        Set<String> seenStudentCodesInFile = new HashSet<>();
        Set<String> seenEmailsInFile = new HashSet<>();
        int validCount = 0;
        int errorCount = 0;

        try (InputStream inputStream = file.getInputStream();
             XSSFWorkbook workbook = new XSSFWorkbook(inputStream)) {

            if (workbook.getNumberOfSheets() == 0) {
                throw new BadRequestException("File Excel không có sheet dữ liệu nào");
            }
            Sheet sheet = workbook.getSheetAt(0);
            if (sheet == null) {
                throw new BadRequestException("File Excel không có dữ liệu");
            }

            validateHeaderRow(sheet.getRow(0), formatter);

            int lastRowNum = sheet.getLastRowNum();
            for (int rowIdx = 1; rowIdx <= lastRowNum; rowIdx++) {
                Row row = sheet.getRow(rowIdx);
                if (row == null || isRowCompletelyBlank(row, formatter)) {
                    continue;
                }

                int excelRowNumber = rowIdx + 1;
                String studentCode = readCellText(row.getCell(0), formatter);
                String fullName = readCellText(row.getCell(1), formatter);
                String email = readCellText(row.getCell(2), formatter);
                String phoneNumber = readCellText(row.getCell(3), formatter);
                String classCode = readCellText(row.getCell(4), formatter);
                String dateOfBirth = readDobRawText(row.getCell(5), formatter);
                String gender = readCellText(row.getCell(6), formatter);
                String facultyCode = readCellText(row.getCell(FACULTY_CODE_COL_INDEX), formatter);

                boolean valid = true;
                String errorReason = null;
                try {
                    ImportedRowIdentity validated = validateRowValues(
                            studentCode, fullName, email, phoneNumber, classCode, dateOfBirth, gender, facultyCode,
                            seenStudentCodesInFile, seenEmailsInFile, true
                    );
                    if (validated != null) {
                        seenStudentCodesInFile.add(validated.studentCode().toUpperCase(Locale.ROOT));
                        if (validated.email() != null) {
                            seenEmailsInFile.add(validated.email());
                        }
                    }
                    validCount++;
                } catch (Exception ex) {
                    valid = false;
                    errorReason = resolveErrorReason(ex);
                    errorCount++;
                }

                previewRows.add(ImportStudentRowDto.builder()
                        .rowNumber(excelRowNumber)
                        .studentCode(studentCode)
                        .fullName(fullName)
                        .email(email)
                        .phoneNumber(phoneNumber)
                        .classCode(classCode)
                        .dateOfBirth(dateOfBirth)
                        .gender(gender)
                        .facultyCode(facultyCode)
                        .valid(valid)
                        .errorReason(errorReason)
                        .build());
            }
        } catch (BadRequestException ex) {
            throw ex;
        } catch (IOException | POIXMLException | IllegalArgumentException ex) {
            throw new BadRequestException("File tải lên không phải định dạng Excel (.xlsx) hợp lệ");
        }

        return ImportStudentsPreviewResponse.builder()
                .totalRows(previewRows.size())
                .validCount(validCount)
                .errorCount(errorCount)
                .rows(previewRows)
                .build();
    }

    @Override
    public ImportStudentsResultResponse importStudentsFromRows(List<ImportStudentRowDto> rows) {
        if (rows == null || rows.isEmpty()) {
            throw new BadRequestException("Danh sách sinh viên import không được để trống");
        }

        int totalRows = 0;
        int successCount = 0;
        int errorCount = 0;
        List<ImportStudentsResultResponse.RowError> errors = new ArrayList<>();
        Set<String> seenStudentCodes = new HashSet<>();
        Set<String> seenEmails = new HashSet<>();

        for (int i = 0; i < rows.size(); i++) {
            ImportStudentRowDto item = rows.get(i);
            if (item == null) {
                continue;
            }
            totalRows++;
            int rowNum = (item.getRowNumber() != null && item.getRowNumber() > 0) ? item.getRowNumber() : (i + 2);
            String rawStudentCode = safeTrim(item.getStudentCode());

            try {
                ImportedRowIdentity imported = executeInNewTransaction(() ->
                        processSingleRowValues(
                                safeTrim(item.getStudentCode()),
                                safeTrim(item.getFullName()),
                                safeTrim(item.getEmail()),
                                safeTrim(item.getPhoneNumber()),
                                safeTrim(item.getClassCode()),
                                safeTrim(item.getDateOfBirth()),
                                safeTrim(item.getGender()),
                                safeTrim(item.getFacultyCode()),
                                seenStudentCodes,
                                seenEmails
                        )
                );
                if (imported != null) {
                    seenStudentCodes.add(imported.studentCode().toUpperCase(Locale.ROOT));
                    if (imported.email() != null) {
                        seenEmails.add(imported.email());
                    }
                }
                successCount++;
            } catch (Exception ex) {
                errorCount++;
                errors.add(ImportStudentsResultResponse.RowError.builder()
                        .rowNumber(rowNum)
                        .studentCode(rawStudentCode.isEmpty() ? null : rawStudentCode)
                        .reason(resolveErrorReason(ex))
                        .build());
            }
        }

        return ImportStudentsResultResponse.builder()
                .totalRows(totalRows)
                .successCount(successCount)
                .errorCount(errorCount)
                .errors(errors)
                .build();
    }

    @Override
    public byte[] generateImportTemplate() {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {

            Sheet sheet = workbook.createSheet("Danh_sach_Sinh_vien");

            CellStyle headerStyle = workbook.createCellStyle();
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            headerStyle.setBorderBottom(BorderStyle.THIN);

            DataFormat dataFormat = workbook.createDataFormat();
            CellStyle textStyle = workbook.createCellStyle();
            textStyle.setDataFormat(dataFormat.getFormat("@"));

            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < TEMPLATE_HEADERS.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(TEMPLATE_HEADERS[i]);
                cell.setCellStyle(headerStyle);
                sheet.setColumnWidth(i, TEMPLATE_COLUMN_WIDTHS[i] * 256);
            }

            writeTemplateRow(sheet.createRow(1), textStyle, new String[]{
                    "24520001", "Nguyễn Văn An", "24520001@gm.uit.edu.vn", "0901234567", "SE104.O11", "2006-05-15", "Nam", "CNPM"
            });
            writeTemplateRow(sheet.createRow(2), textStyle, new String[]{
                    "24520002", "Trần Thị Bình", "24520002@gm.uit.edu.vn", "0912345678", "SE104.O11", "20/08/2006", "Nữ", "CNPM"
            });

            workbook.write(outputStream);
            return outputStream.toByteArray();
        } catch (IOException ex) {
            throw new BadRequestException("Không thể tạo file Excel mẫu. Vui lòng thử lại sau.");
        }
    }

    private void writeTemplateRow(Row row, CellStyle textStyle, String[] values) {
        for (int i = 0; i < values.length; i++) {
            Cell cell = row.createCell(i);
            cell.setCellValue(values[i]);
            if (i == 0 || i == 3 || i == 5) {
                cell.setCellStyle(textStyle);
            }
        }
    }

    private void validateUploadedFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Vui lòng chọn file Excel (.xlsx) để import");
        }
        String originalFilename = file.getOriginalFilename();
        if (originalFilename != null && !originalFilename.isBlank()
                && !originalFilename.trim().toLowerCase(Locale.ROOT).endsWith(".xlsx")) {
            throw new BadRequestException("Chỉ hỗ trợ định dạng file Excel (.xlsx)");
        }
    }

    private void validateHeaderRow(Row headerRow, DataFormatter formatter) {
        if (headerRow == null || isRowCompletelyBlank(headerRow, formatter)) {
            throw new BadRequestException(
                    "File Excel thiếu dòng tiêu đề chuẩn (" + String.join(", ", TEMPLATE_HEADERS) + ")"
            );
        }

        Locale viLocale = Locale.forLanguageTag("vi");
        for (int i = 0; i < REQUIRED_BASE_COLUMN_COUNT; i++) {
            String expected = TEMPLATE_HEADERS[i];
            String actual = normalizeHeader(readCellText(headerRow.getCell(i), formatter));
            if (!expected.toLowerCase(viLocale).equals(actual.toLowerCase(viLocale))) {
                throw new BadRequestException(
                        "File Excel sai cấu trúc cột mẫu ở cột " + (i + 1)
                                + " (yêu cầu '" + expected + "', thực tế '" + actual + "')"
                );
            }
        }

        // Cột thứ 8 ("Mã khoa") là tùy chọn trên file 7 cột cũ; nếu có dữ liệu tiêu đề phải khớp "Mã khoa"
        String actualFacultyHeader = normalizeHeader(readCellText(headerRow.getCell(FACULTY_CODE_COL_INDEX), formatter));
        String expectedFacultyHeader = TEMPLATE_HEADERS[FACULTY_CODE_COL_INDEX];
        if (!actualFacultyHeader.isEmpty()
                && !expectedFacultyHeader.toLowerCase(viLocale).equals(actualFacultyHeader.toLowerCase(viLocale))) {
            throw new BadRequestException(
                    "File Excel sai cấu trúc cột mẫu ở cột " + (FACULTY_CODE_COL_INDEX + 1)
                            + " (yêu cầu '" + expectedFacultyHeader + "', thực tế '" + actualFacultyHeader + "')"
            );
        }
    }

    private String normalizeHeader(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        return raw.trim().replaceAll("\\s+", " ");
    }

    private ImportedRowIdentity processSingleRow(
            Row row,
            DataFormatter formatter,
            Set<String> seenStudentCodesInFile,
            Set<String> seenEmailsInFile
    ) {
        String studentCode = validateStudentCode(readCellText(row.getCell(0), formatter));
        String fullName = validateFullName(readCellText(row.getCell(1), formatter));
        String email = validateEmail(readCellText(row.getCell(2), formatter));
        String phoneNumber = validatePhoneNumber(readCellText(row.getCell(3), formatter));
        String classCode = validateClassCode(readCellText(row.getCell(4), formatter));
        LocalDate dateOfBirth = parseAndValidateDateOfBirth(row.getCell(5), formatter);
        String gender = validateGender(readCellText(row.getCell(6), formatter));
        String facultyCode = validateFacultyCode(readCellText(row.getCell(FACULTY_CODE_COL_INDEX), formatter));

        String upperStudentCode = studentCode.toUpperCase(Locale.ROOT);
        if (seenStudentCodesInFile.contains(upperStudentCode)
                || userRepository.existsByUsernameIgnoreCase(studentCode)
                || studentRepository.existsByStudentCodeIgnoreCase(studentCode)) {
            throw new DuplicateResourceException("MSSV '" + studentCode + "' đã tồn tại trên hệ thống");
        }

        if (email != null && (seenEmailsInFile.contains(email) || userRepository.existsByEmailIgnoreCase(email))) {
            throw new DuplicateResourceException("Email '" + email + "' đã được sử dụng bởi tài khoản khác");
        }

        AcademicClass academicClass = resolveAcademicClass(classCode, facultyCode, studentCode);

        User newUser = new User(
                studentCode,
                passwordEncoder.encode(resolveDefaultInitialCredential()),
                fullName,
                Role.SINH_VIEN,
                UserStatus.ACTIVE
        );
        newUser.setEmail(email);
        newUser.setPhoneNumber(phoneNumber);

        User savedUser = userRepository.save(newUser);

        Student student = Student.builder()
                .user(savedUser)
                .studentCode(studentCode)
                .academicClass(academicClass)
                .dateOfBirth(dateOfBirth)
                .gender(gender)
                .build();

        Student savedStudent = studentRepository.save(student);
        savedUser.setStudent(savedStudent);

        return new ImportedRowIdentity(studentCode, email);
    }

    private <T> T executeInNewTransaction(java.util.function.Supplier<T> action) {
        if (requiresNewTransactionTemplate == null) {
            return action.get();
        }
        return requiresNewTransactionTemplate.execute(status -> action.get());
    }

    private boolean isRowCompletelyBlank(Row row, DataFormatter formatter) {
        for (int col = 0; col < COLUMN_COUNT; col++) {
            Cell cell = row.getCell(col);
            if (col == 5 && cell != null && cell.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)) {
                return false;
            }
            if (!readCellText(cell, formatter).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private String readCellText(Cell cell, DataFormatter formatter) {
        if (cell == null) {
            return "";
        }
        String formatted = formatter.formatCellValue(cell);
        return formatted != null ? formatted.trim() : "";
    }

    private String validateStudentCode(String rawStudentCode) {
        if (rawStudentCode.isEmpty()) {
            throw new BadRequestException("MSSV không được để trống");
        }
        if (WHITESPACE_PATTERN.matcher(rawStudentCode).find()) {
            throw new BadRequestException("MSSV không được chứa khoảng trắng");
        }
        if (rawStudentCode.length() > MAX_STUDENT_CODE_LENGTH) {
            throw new BadRequestException("MSSV không được vượt quá " + MAX_STUDENT_CODE_LENGTH + " ký tự");
        }
        return rawStudentCode;
    }

    private String validateFullName(String rawFullName) {
        if (rawFullName.isEmpty()) {
            throw new BadRequestException("Họ tên không được để trống");
        }
        if (rawFullName.length() > MAX_FULL_NAME_LENGTH) {
            throw new BadRequestException("Họ tên không được vượt quá " + MAX_FULL_NAME_LENGTH + " ký tự");
        }
        return rawFullName;
    }

    private String validateEmail(String rawEmail) {
        if (rawEmail.isEmpty()) {
            return null;
        }
        String normalized = rawEmail.toLowerCase(Locale.ROOT);
        if (normalized.length() > MAX_EMAIL_LENGTH || !isValidEmail(normalized)) {
            throw new BadRequestException("Email không đúng định dạng hoặc vượt quá " + MAX_EMAIL_LENGTH + " ký tự");
        }
        return normalized;
    }

    private boolean isValidEmail(String email) {
        if (WHITESPACE_PATTERN.matcher(email).find()) {
            return false;
        }
        int atIndex = email.indexOf('@');
        if (atIndex <= 0 || atIndex != email.lastIndexOf('@') || atIndex == email.length() - 1) {
            return false;
        }
        String domain = email.substring(atIndex + 1);
        int dotIndex = domain.indexOf('.');
        return dotIndex > 0 && dotIndex < domain.length() - 1 && !domain.contains("..");
    }

    private String validatePhoneNumber(String rawPhone) {
        if (rawPhone.isEmpty()) {
            return null;
        }
        if (rawPhone.length() > MAX_PHONE_LENGTH) {
            throw new BadRequestException("SĐT không được vượt quá " + MAX_PHONE_LENGTH + " ký tự");
        }
        return rawPhone;
    }

    private String validateClassCode(String rawClassCode) {
        if (rawClassCode.isEmpty()) {
            return null;
        }
        if (rawClassCode.length() > MAX_CLASS_CODE_LENGTH) {
            throw new BadRequestException("Mã lớp không được vượt quá " + MAX_CLASS_CODE_LENGTH + " ký tự");
        }
        return rawClassCode;
    }

    private String validateFacultyCode(String rawFacultyCode) {
        if (rawFacultyCode.isEmpty()) {
            return null;
        }
        if (rawFacultyCode.length() > MAX_FACULTY_CODE_LENGTH) {
            throw new BadRequestException("Mã khoa không được vượt quá " + MAX_FACULTY_CODE_LENGTH + " ký tự");
        }
        return rawFacultyCode;
    }

    private AcademicClass resolveAcademicClass(String classCode, String facultyCode, String studentCode) {
        if (classCode == null) {
            return null;
        }
        if (academicClassRepository == null) {
            throw new BadRequestException("Hệ thống chưa sẵn sàng tra cứu mã lớp học");
        }
        return academicClassRepository.findByClassCodeIgnoreCase(classCode)
                .orElseGet(() -> createAcademicClassForImport(classCode, facultyCode, studentCode));
    }

    private AcademicClass createAcademicClassForImport(String classCode, String facultyCode, String studentCode) {
        if (facultyCode == null) {
            throw new ResourceNotFoundException(
                    "Không tìm thấy lớp học với mã lớp: " + classCode
                            + ". Vui lòng nhập thêm cột 'Mã khoa' để tự động tạo lớp mới"
            );
        }
        if (facultyRepository == null) {
            throw new BadRequestException("Hệ thống chưa sẵn sàng tra cứu mã khoa để tạo lớp mới");
        }
        Faculty faculty = facultyRepository.findByFacultyCodeIgnoreCase(facultyCode)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khoa với mã khoa: " + facultyCode));

        String academicYear = inferAcademicYear(studentCode);
        AcademicClass newClass = new AcademicClass(classCode, classCode, academicYear, faculty);
        return academicClassRepository.save(newClass);
    }

    private String inferAcademicYear(String studentCode) {
        if (studentCode != null && studentCode.length() >= 2
                && Character.isDigit(studentCode.charAt(0))
                && Character.isDigit(studentCode.charAt(1))) {
            int entryYear = 2000 + Integer.parseInt(studentCode.substring(0, 2));
            int cohort = entryYear - UIT_COHORT_BASE_YEAR;
            if (cohort > 0 && cohort <= 99) {
                return "K" + cohort;
            }
        }
        return "K" + LocalDate.now(clock).getYear();
    }

    private LocalDate parseAndValidateDateOfBirth(Cell cell, DataFormatter formatter) {
        if (cell == null) {
            return null;
        }

        LocalDate dob = null;
        if (cell.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)) {
            dob = cell.getLocalDateTimeCellValue().toLocalDate();
        } else {
            String rawDob = readCellText(cell, formatter);
            if (rawDob.isEmpty()) {
                return null;
            }
            for (DateTimeFormatter dtf : DOB_FORMATTERS) {
                try {
                    dob = LocalDate.parse(rawDob, dtf);
                    break;
                } catch (DateTimeParseException ignored) {
                    // thử định dạng tiếp theo
                }
            }
            if (dob == null) {
                throw new BadRequestException("Ngày sinh không đúng định dạng (chấp nhận yyyy-MM-dd hoặc dd/MM/yyyy)");
            }
        }

        if (dob.isAfter(LocalDate.now(clock))) {
            throw new BadRequestException("Ngày sinh không được lớn hơn ngày hiện tại");
        }
        return dob;
    }

    private String validateGender(String rawGender) {
        if (rawGender.isEmpty()) {
            return null;
        }
        if (rawGender.length() > MAX_GENDER_LENGTH) {
            throw new BadRequestException("Giới tính không được vượt quá " + MAX_GENDER_LENGTH + " ký tự");
        }
        return rawGender;
    }

    private String safeTrim(String value) {
        return value == null ? "" : value.trim();
    }

    private String readDobRawText(Cell cell, DataFormatter formatter) {
        if (cell == null) {
            return "";
        }
        if (cell.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)) {
            return cell.getLocalDateTimeCellValue().toLocalDate().toString();
        }
        return readCellText(cell, formatter);
    }

    private ImportedRowIdentity validateRowValues(
            String rawStudentCode,
            String rawFullName,
            String rawEmail,
            String rawPhone,
            String rawClassCode,
            String rawDob,
            String rawGender,
            String rawFacultyCode,
            Set<String> seenStudentCodesInFile,
            Set<String> seenEmailsInFile,
            boolean checkClassWithoutCreating
    ) {
        String studentCode = validateStudentCode(rawStudentCode);
        validateFullName(rawFullName);
        String email = validateEmail(rawEmail);
        validatePhoneNumber(rawPhone);
        String classCode = validateClassCode(rawClassCode);
        parseDateString(rawDob);
        validateGender(rawGender);
        String facultyCode = validateFacultyCode(rawFacultyCode);

        String upperStudentCode = studentCode.toUpperCase(Locale.ROOT);
        if (seenStudentCodesInFile.contains(upperStudentCode)
                || userRepository.existsByUsernameIgnoreCase(studentCode)
                || studentRepository.existsByStudentCodeIgnoreCase(studentCode)) {
            throw new DuplicateResourceException("MSSV '" + studentCode + "' đã tồn tại trên hệ thống");
        }

        if (email != null && (seenEmailsInFile.contains(email) || userRepository.existsByEmailIgnoreCase(email))) {
            throw new DuplicateResourceException("Email '" + email + "' đã được sử dụng bởi tài khoản khác");
        }

        if (checkClassWithoutCreating && classCode != null) {
            boolean classExists = academicClassRepository != null
                    && academicClassRepository.findByClassCodeIgnoreCase(classCode).isPresent();
            if (!classExists) {
                if (facultyCode == null) {
                    throw new ResourceNotFoundException(
                            "Không tìm thấy lớp học với mã lớp: " + classCode
                                    + ". Vui lòng nhập thêm cột 'Mã khoa' để tự động tạo lớp mới"
                    );
                }
                boolean facultyExists = facultyRepository != null
                        && facultyRepository.findByFacultyCodeIgnoreCase(facultyCode).isPresent();
                if (!facultyExists) {
                    throw new ResourceNotFoundException("Không tìm thấy khoa với mã khoa: " + facultyCode);
                }
            }
        }

        return new ImportedRowIdentity(studentCode, email);
    }

    private ImportedRowIdentity processSingleRowValues(
            String rawStudentCode,
            String rawFullName,
            String rawEmail,
            String rawPhone,
            String rawClassCode,
            String rawDob,
            String rawGender,
            String rawFacultyCode,
            Set<String> seenStudentCodesInFile,
            Set<String> seenEmailsInFile
    ) {
        String studentCode = validateStudentCode(rawStudentCode);
        String fullName = validateFullName(rawFullName);
        String email = validateEmail(rawEmail);
        String phoneNumber = validatePhoneNumber(rawPhone);
        String classCode = validateClassCode(rawClassCode);
        LocalDate dateOfBirth = parseDateString(rawDob);
        String gender = validateGender(rawGender);
        String facultyCode = validateFacultyCode(rawFacultyCode);

        String upperStudentCode = studentCode.toUpperCase(Locale.ROOT);
        if (seenStudentCodesInFile.contains(upperStudentCode)
                || userRepository.existsByUsernameIgnoreCase(studentCode)
                || studentRepository.existsByStudentCodeIgnoreCase(studentCode)) {
            throw new DuplicateResourceException("MSSV '" + studentCode + "' đã tồn tại trên hệ thống");
        }

        if (email != null && (seenEmailsInFile.contains(email) || userRepository.existsByEmailIgnoreCase(email))) {
            throw new DuplicateResourceException("Email '" + email + "' đã được sử dụng bởi tài khoản khác");
        }

        AcademicClass academicClass = resolveAcademicClass(classCode, facultyCode, studentCode);

        User newUser = new User(
                studentCode,
                passwordEncoder.encode(resolveDefaultInitialCredential()),
                fullName,
                Role.SINH_VIEN,
                UserStatus.ACTIVE
        );
        newUser.setEmail(email);
        newUser.setPhoneNumber(phoneNumber);

        User savedUser = userRepository.save(newUser);

        Student student = Student.builder()
                .user(savedUser)
                .studentCode(studentCode)
                .academicClass(academicClass)
                .dateOfBirth(dateOfBirth)
                .gender(gender)
                .build();

        Student savedStudent = studentRepository.save(student);
        savedUser.setStudent(savedStudent);

        return new ImportedRowIdentity(studentCode, email);
    }

    private LocalDate parseDateString(String rawDob) {
        if (rawDob == null || rawDob.isEmpty()) {
            return null;
        }
        LocalDate dob = null;
        for (DateTimeFormatter dtf : DOB_FORMATTERS) {
            try {
                dob = LocalDate.parse(rawDob, dtf);
                break;
            } catch (DateTimeParseException ignored) {
                // thử định dạng tiếp theo
            }
        }
        if (dob == null) {
            throw new BadRequestException("Ngày sinh không đúng định dạng (chấp nhận yyyy-MM-dd hoặc dd/MM/yyyy)");
        }
        if (dob.isAfter(LocalDate.now(clock))) {
            throw new BadRequestException("Ngày sinh không được lớn hơn ngày hiện tại");
        }
        return dob;
    }

    private String resolveErrorReason(Exception ex) {
        if (ex instanceof DataIntegrityViolationException) {
            return "Dữ liệu bị trùng hoặc vi phạm ràng buộc cơ sở dữ liệu";
        }
        if (ex.getMessage() != null && !ex.getMessage().isBlank()) {
            return ex.getMessage();
        }
        return "Dữ liệu dòng không hợp lệ";
    }

    private String resolveDefaultInitialCredential() {
        if (defaultInitialCredential.isEmpty()) {
            throw new IllegalStateException(
                    "Chưa cấu hình mật khẩu mặc định của hệ thống (app.user.default-initial-credential).");
        }
        return defaultInitialCredential;
    }

    private record ImportedRowIdentity(String studentCode, String email) {
    }
}
