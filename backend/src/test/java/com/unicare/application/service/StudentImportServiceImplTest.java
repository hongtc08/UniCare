package com.unicare.application.service;

import com.unicare.application.dto.response.ImportStudentsResultResponse;
import com.unicare.application.service.impl.StudentImportServiceImpl;
import com.unicare.common.exception.BadRequestException;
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
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CreationHelper;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StudentImportServiceImplTest {

    private static final String TEST_INITIAL_CREDENTIAL = "TestCredential@123";

    @Mock
    private UserRepository userRepository;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private AcademicClassRepository academicClassRepository;

    @Mock
    private FacultyRepository facultyRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    private PlatformTransactionManager transactionManager;
    private StudentImportServiceImpl studentImportService;

    private Faculty faculty;
    private AcademicClass academicClass;

    @BeforeEach
    void setUp() {
        transactionManager = mock(PlatformTransactionManager.class);
        lenient().when(transactionManager.getTransaction(any(TransactionDefinition.class)))
                .thenAnswer(inv -> new SimpleTransactionStatus());

        Clock fixedClock = Clock.fixed(
                Instant.parse("2026-12-10T03:00:00Z"),
                StudentImportServiceImpl.VIETNAM_ZONE
        );
        org.springframework.transaction.support.TransactionTemplate requiresNewTemplate =
                new org.springframework.transaction.support.TransactionTemplate(transactionManager);
        requiresNewTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        studentImportService = new StudentImportServiceImpl(
                userRepository,
                studentRepository,
                academicClassRepository,
                facultyRepository,
                passwordEncoder,
                requiresNewTemplate,
                fixedClock,
                TEST_INITIAL_CREDENTIAL
        );

        faculty = new Faculty(1, "CNPM", "Công nghệ Phần mềm");
        academicClass = new AcademicClass(10, "SE104.O11", "KTPM K19", "K19", faculty);

        lenient().when(passwordEncoder.encode(anyString())).thenAnswer(inv -> "BCRYPT_" + inv.getArgument(0));
        AtomicLong idSeq = new AtomicLong(100L);
        lenient().when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            if (u.getId() == null) {
                u.setId(idSeq.incrementAndGet());
            }
            return u;
        });
        lenient().when(studentRepository.save(any(Student.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    @DisplayName("generateImportTemplate: Tạo file .xlsx hợp lệ đủ 8 header chuẩn (gồm Mã khoa) và 2 dòng mẫu")
    void generateImportTemplate_ReturnsValidXlsx() throws Exception {
        byte[] bytes = studentImportService.generateImportTemplate();
        assertThat(bytes).isNotEmpty();

        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            Sheet sheet = wb.getSheetAt(0);
            assertThat(sheet.getSheetName()).isEqualTo("Danh_sach_Sinh_vien");
            Row header = sheet.getRow(0);
            assertThat(header.getCell(0).getStringCellValue()).isEqualTo("MSSV");
            assertThat(header.getCell(1).getStringCellValue()).isEqualTo("Họ tên");
            assertThat(header.getCell(2).getStringCellValue()).isEqualTo("Email");
            assertThat(header.getCell(3).getStringCellValue()).isEqualTo("SĐT");
            assertThat(header.getCell(4).getStringCellValue()).isEqualTo("Mã lớp");
            assertThat(header.getCell(5).getStringCellValue()).isEqualTo("Ngày sinh");
            assertThat(header.getCell(6).getStringCellValue()).isEqualTo("Giới tính");
            assertThat(header.getCell(7).getStringCellValue()).isEqualTo("Mã khoa");

            assertThat(sheet.getRow(1).getCell(0).getStringCellValue()).isEqualTo("24520001");
            assertThat(sheet.getRow(1).getCell(7).getStringCellValue()).isEqualTo("CNPM");
            assertThat(sheet.getRow(2).getCell(0).getStringCellValue()).isEqualTo("24520002");
            assertThat(sheet.getRow(2).getCell(7).getStringCellValue()).isEqualTo("CNPM");
        }
    }

    @Test
    @DisplayName("importStudentsFromExcel: Xử lý độc lập từng dòng (dòng hợp lệ commit, dòng lỗi rollback riêng và ghi errors)")
    void importStudentsFromExcel_MixedRows_ProcessesRowByRowWithoutGlobalRollback() throws Exception {
        when(academicClassRepository.findByClassCodeIgnoreCase("SE104.O11")).thenReturn(Optional.of(academicClass));
        when(academicClassRepository.findByClassCodeIgnoreCase("NO_CLASS")).thenReturn(Optional.empty());

        when(userRepository.existsByUsernameIgnoreCase(anyString()))
                .thenAnswer(inv -> "24520999".equalsIgnoreCase(inv.getArgument(0)));
        when(userRepository.existsByEmailIgnoreCase(anyString()))
                .thenAnswer(inv -> "dup@gm.uit.edu.vn".equalsIgnoreCase(inv.getArgument(0)));

        // Giả lập lỗi DB bất ngờ ở 1 dòng cụ thể nhưng không làm hỏng các dòng trước/sau
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            if ("24520008".equals(u.getUsername())) {
                throw new DataIntegrityViolationException("duplicate key");
            }
            if (u.getId() == null) {
                u.setId(System.nanoTime());
            }
            return u;
        });

        byte[] excelBytes = buildWorkbookBytes(List.of(
                // Row 2: Hợp lệ đầy đủ (yyyy-MM-dd)
                new Object[]{"24520001", "Nguyễn Văn An", "24520001@gm.uit.edu.vn", "0901234567", "SE104.O11", "2006-05-15", "Nam"},
                // Row 3: Hợp lệ tối thiểu (dd/MM/yyyy, email/phone/class/gender trống)
                new Object[]{"24520002", "Trần Thị Bình", "", "", "", "20/08/2006", ""},
                // Row 4: Trắng hoàn toàn -> bỏ qua không tính vào totalRows
                new Object[]{"", "", "", "", "", "", ""},
                // Row 5: Hợp lệ với Excel Date cell
                new Object[]{"24520003", "Lê Hoàng C", "24520003@gm.uit.edu.vn", "0902223334", "SE104.O11",
                        Date.from(LocalDate.of(2005, 11, 2).atStartOfDay(ZoneOffset.UTC).toInstant()), "Nữ"},
                // Row 6: Lỗi MSSV > 10 ký tự
                new Object[]{"12345678901", "Quá Dài MSSV", "", "", "", "", ""},
                // Row 7: Lỗi trùng MSSV trong DB
                new Object[]{"24520999", "Trùng DB", "", "", "", "", ""},
                // Row 8: Lỗi trùng MSSV trong chính file Excel (trùng Row 2)
                new Object[]{"24520001", "Trùng Trong File", "", "", "", "", ""},
                // Row 9: Lỗi trùng Email DB
                new Object[]{"24520004", "Trùng Email", "dup@gm.uit.edu.vn", "", "", "", ""},
                // Row 10: Lỗi sai định dạng email
                new Object[]{"24520005", "Email Sai", "not-an-email", "", "", "", ""},
                // Row 11: Lỗi SĐT > 15 ký tự
                new Object[]{"24520006", "SĐT Dài", "", "0123456789012345", "", "", ""},
                // Row 12: Lỗi Mã lớp không tồn tại
                new Object[]{"24520007", "Sai Lớp", "", "", "NO_CLASS", "", ""},
                // Row 13: Lỗi DataIntegrityViolationException khi save
                new Object[]{"24520008", "Lỗi DB Save", "", "", "", "", ""},
                // Row 14: Lỗi ngày sinh tương lai
                new Object[]{"24520009", "Ngày Sinh Tương Lai", "", "", "", "2099-01-01", ""},
                // Row 15: Lỗi thiếu họ tên
                new Object[]{"24520010", "   ", "", "", "", "", ""},
                // Row 16: Lỗi giới tính > 10 ký tự
                new Object[]{"24520011", "Giới Tính Dài", "", "", "", "", "KhongXacDinh"},
                // Row 17: Dòng hợp lệ cuối file sau các dòng lỗi
                new Object[]{"24520012", "Phạm Minh D", "24520012@gm.uit.edu.vn", "0988777666", "SE104.O11", "2006/03/10", "Nam"}
        ));

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "students.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                excelBytes
        );

        ImportStudentsResultResponse result = studentImportService.importStudentsFromExcel(file);

        assertThat(result.getTotalRows()).isEqualTo(15);
        assertThat(result.getErrors()).hasSize(11);
        assertThat(result.getSuccessCount()).isEqualTo(4);
        assertThat(result.getErrorCount()).isEqualTo(11);

        assertThat(result.getErrors()).extracting(ImportStudentsResultResponse.RowError::getRowNumber)
                .containsExactly(6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16);
        assertThat(result.getErrors().get(0).getReason()).contains("10 ký tự");
        assertThat(result.getErrors().get(1).getReason()).contains("đã tồn tại");
        assertThat(result.getErrors().get(2).getReason()).contains("đã tồn tại");
        assertThat(result.getErrors().get(3).getReason()).contains("Email");
        assertThat(result.getErrors().get(6).getReason()).contains("NO_CLASS");
        assertThat(result.getErrors().get(7).getReason()).contains("cơ sở dữ liệu");

        ArgumentCaptor<Student> studentCaptor = ArgumentCaptor.forClass(Student.class);
        verify(studentRepository, times(4)).save(studentCaptor.capture());
        List<Student> savedStudents = studentCaptor.getAllValues();
        assertThat(savedStudents).allSatisfy(s -> assertThat(s.getId()).isNull());
        assertThat(savedStudents).extracting(Student::getStudentCode)
                .containsExactly("24520001", "24520002", "24520003", "24520012");
        assertThat(savedStudents.get(0).getUser().getPassword())
                .isEqualTo("BCRYPT_" + TEST_INITIAL_CREDENTIAL);
        assertThat(savedStudents.get(0).getUser().getRole()).isEqualTo(Role.SINH_VIEN);
        assertThat(savedStudents.get(0).getUser().getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(savedStudents.get(0).getAcademicClass()).isEqualTo(academicClass);

        // Xác nhận mỗi dòng được chạy trong TransactionDefinition REQUIRES_NEW và rollback riêng dòng lỗi
        ArgumentCaptor<TransactionDefinition> txDefCaptor = ArgumentCaptor.forClass(TransactionDefinition.class);
        verify(transactionManager, times(15)).getTransaction(txDefCaptor.capture());
        assertThat(txDefCaptor.getAllValues())
                .allSatisfy(def -> assertThat(def.getPropagationBehavior()).isEqualTo(TransactionDefinition.PROPAGATION_REQUIRES_NEW));
        verify(transactionManager, times(4)).commit(any());
        verify(transactionManager, times(11)).rollback(any());
    }

    @Test
    @DisplayName("importStudentsFromExcel: Từ chối file rỗng, sai đuôi hoặc file hỏng")
    void importStudentsFromExcel_InvalidFiles_ThrowsBadRequest() {
        assertThatThrownBy(() -> studentImportService.importStudentsFromExcel(null))
                .isInstanceOf(BadRequestException.class);

        MockMultipartFile emptyFile = new MockMultipartFile("file", "empty.xlsx", "application/octet-stream", new byte[0]);
        assertThatThrownBy(() -> studentImportService.importStudentsFromExcel(emptyFile))
                .isInstanceOf(BadRequestException.class);

        MockMultipartFile csvFile = new MockMultipartFile("file", "students.csv", "text/csv", "a,b,c".getBytes());
        assertThatThrownBy(() -> studentImportService.importStudentsFromExcel(csvFile))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining(".xlsx");

        MockMultipartFile corruptFile = new MockMultipartFile("file", "bad.xlsx", "application/octet-stream", "not-an-xlsx".getBytes());
        assertThatThrownBy(() -> studentImportService.importStudentsFromExcel(corruptFile))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("không phải định dạng Excel");
    }

    @Test
    @DisplayName("importStudentsFromExcel: Từ chối khi thiếu dòng tiêu đề hoặc sai cấu trúc cột mẫu")
    void importStudentsFromExcel_InvalidHeaderRow_ThrowsBadRequest() throws Exception {
        byte[] missingHeaderBytes = buildWorkbookWithCustomHeaders(null, List.<Object[]>of(
                new Object[]{"24520001", "Nguyễn Văn An", "an@uit.edu.vn", "0901112223", "SE104.O11", "2006-01-15", "Nam"}
        ));
        MockMultipartFile missingHeaderFile = new MockMultipartFile(
                "file", "missing-header.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                missingHeaderBytes
        );
        assertThatThrownBy(() -> studentImportService.importStudentsFromExcel(missingHeaderFile))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("tiêu đề chuẩn");

        String[] swappedHeaders = {"Họ tên", "MSSV", "Email", "SĐT", "Mã lớp", "Ngày sinh", "Giới tính"};
        byte[] wrongColumnBytes = buildWorkbookWithCustomHeaders(swappedHeaders, List.<Object[]>of(
                new Object[]{"Nguyễn Văn An", "24520001", "an@uit.edu.vn", "0901112223", "SE104.O11", "2006-01-15", "Nam"}
        ));
        MockMultipartFile wrongColumnFile = new MockMultipartFile(
                "file", "wrong-columns.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                wrongColumnBytes
        );
        assertThatThrownBy(() -> studentImportService.importStudentsFromExcel(wrongColumnFile))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("sai cấu trúc cột mẫu");

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    @DisplayName("importStudentsFromExcel: Chấp nhận dòng tiêu đề đúng nhưng khác hoa/thường hoặc dư khoảng trắng")
    void importStudentsFromExcel_FlexibleHeaderWhitespaceAndCase_Succeeds() throws Exception {
        String[] flexibleHeaders = {" mssv ", "Họ   tên", "EMAIL", "sđt", "mã lớp", "Ngày  sinh", "giới tính"};
        byte[] bytes = buildWorkbookWithCustomHeaders(flexibleHeaders, List.<Object[]>of(
                new Object[]{"24520099", "Nguyễn Minh Khôi", "khoi@uit.edu.vn", "0909888777", "SE104.O11", "2006-05-20", "Nam"}
        ));
        when(academicClassRepository.findByClassCodeIgnoreCase("SE104.O11")).thenReturn(Optional.of(academicClass));

        MockMultipartFile file = new MockMultipartFile(
                "file", "flexible-headers.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                bytes
        );

        ImportStudentsResultResponse result = studentImportService.importStudentsFromExcel(file);
        assertThat(result.getTotalRows()).isEqualTo(1);
        assertThat(result.getSuccessCount()).isEqualTo(1);
        assertThat(result.getErrorCount()).isEqualTo(0);
    }

    @Test
    @DisplayName("importStudentsFromExcel: Tự động tạo AcademicClass theo Mã khoa khi lớp chưa tồn tại và báo lỗi khi thiếu/sai Mã khoa")
    void importStudentsFromExcel_AutoCreatesAcademicClassByFacultyCode() throws Exception {
        Faculty khmtFaculty = new Faculty(2, "KHMT", "Khoa học Máy tính");
        java.util.Map<String, AcademicClass> dynamicClasses = new java.util.HashMap<>();
        dynamicClasses.put("SE104.O11", academicClass);
        java.util.concurrent.atomic.AtomicInteger classIdSeq = new java.util.concurrent.atomic.AtomicInteger(20);

        when(academicClassRepository.findByClassCodeIgnoreCase(anyString()))
                .thenAnswer(inv -> Optional.ofNullable(dynamicClasses.get(inv.<String>getArgument(0).toUpperCase(java.util.Locale.ROOT))));
        when(academicClassRepository.save(any(AcademicClass.class))).thenAnswer(inv -> {
            AcademicClass created = inv.getArgument(0);
            created.setId(classIdSeq.incrementAndGet());
            dynamicClasses.put(created.getClassCode().toUpperCase(java.util.Locale.ROOT), created);
            return created;
        });
        when(facultyRepository.findByFacultyCodeIgnoreCase(anyString())).thenAnswer(inv -> {
            String code = inv.getArgument(0);
            if ("CNPM".equalsIgnoreCase(code)) {
                return Optional.of(faculty);
            }
            if ("KHMT".equalsIgnoreCase(code)) {
                return Optional.of(khmtFaculty);
            }
            return Optional.empty();
        });

        String[] headers8 = {"MSSV", "Họ tên", "Email", "SĐT", "Mã lớp", "Ngày sinh", "Giới tính", " mã   khoa "};
        byte[] bytes = buildWorkbookWithCustomHeaders(headers8, List.of(
                // Row 2: Lớp mới SE999.K19 + Mã khoa CNPM -> tự tạo lớp với academicYear K19
                new Object[]{"24520101", "Nguyễn Văn Mới", "24520101@gm.uit.edu.vn", "0901111111", "SE999.K19", "2006-01-10", "Nam", "CNPM"},
                // Row 3: Cùng lớp SE999.K19 vừa tạo, bỏ trống Mã khoa -> dùng lại lớp vừa tạo
                new Object[]{"24520102", "Trần Thị Thứ Hai", "24520102@gm.uit.edu.vn", "0901111112", "SE999.K19", "2006-02-10", "Nữ", ""},
                // Row 4: MSSV dạng chữ -> fallback academicYear = K2026
                new Object[]{"SV202601", "Lê Quốc Bảo", "sv202601@gm.uit.edu.vn", "", "AI101", "2006-03-10", "Nam", "KHMT"},
                // Row 5: MSSV 2 chữ số đầu tạo khóa <= 0 (01 -> 2001 - 2005 = -4) -> fallback K2026
                new Object[]{"01520001", "Phạm Cựu SV", "", "", "AI102", "", "", "KHMT"},
                // Row 6: Lớp mới nhưng thiếu Mã khoa -> lỗi yêu cầu Mã khoa
                new Object[]{"24520103", "Thiếu Mã Khoa", "", "", "NEWCLS01", "", "", ""},
                // Row 7: Lớp mới nhưng Mã khoa không tồn tại -> 404
                new Object[]{"24520104", "Sai Mã Khoa", "", "", "NEWCLS02", "", "", "NOFAC"},
                // Row 8: Mã khoa vượt quá 10 ký tự -> lỗi validation
                new Object[]{"24520105", "Mã Khoa Quá Dài", "", "", "NEWCLS03", "", "", "MA_KHOA_DAI_11"}
        ));

        MockMultipartFile file = new MockMultipartFile(
                "file", "auto-class.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                bytes
        );

        ImportStudentsResultResponse result = studentImportService.importStudentsFromExcel(file);

        assertThat(result.getTotalRows()).isEqualTo(7);
        assertThat(result.getSuccessCount()).isEqualTo(4);
        assertThat(result.getErrorCount()).isEqualTo(3);
        assertThat(result.getErrors()).extracting(ImportStudentsResultResponse.RowError::getRowNumber)
                .containsExactly(6, 7, 8);
        assertThat(result.getErrors().get(0).getReason()).contains("Mã khoa");
        assertThat(result.getErrors().get(1).getReason()).contains("NOFAC");
        assertThat(result.getErrors().get(2).getReason()).contains("10 ký tự");

        ArgumentCaptor<AcademicClass> classCaptor = ArgumentCaptor.forClass(AcademicClass.class);
        verify(academicClassRepository, times(3)).save(classCaptor.capture());
        List<AcademicClass> createdClasses = classCaptor.getAllValues();
        assertThat(createdClasses).extracting(AcademicClass::getClassCode)
                .containsExactly("SE999.K19", "AI101", "AI102");
        assertThat(createdClasses).extracting(AcademicClass::getAcademicYear)
                .containsExactly("K19", "K2026", "K2026");
        assertThat(createdClasses.get(0).getFaculty()).isEqualTo(faculty);
        assertThat(createdClasses.get(1).getFaculty()).isEqualTo(khmtFaculty);

        // Kiểm tra tiêu đề cột 8 sai tên -> BadRequestException
        String[] badCol8Headers = {"MSSV", "Họ tên", "Email", "SĐT", "Mã lớp", "Ngày sinh", "Giới tính", "Tên khoa"};
        byte[] badCol8Bytes = buildWorkbookWithCustomHeaders(badCol8Headers, List.<Object[]>of(
                new Object[]{"24520200", "Test", "", "", "SE104.O11", "", "", "CNPM"}
        ));
        MockMultipartFile badCol8File = new MockMultipartFile(
                "file", "bad-col8.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                badCol8Bytes
        );
        assertThatThrownBy(() -> studentImportService.importStudentsFromExcel(badCol8File))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Mã khoa");

        // Kiểm tra constructor @Autowired và nhánh facultyRepository == null
        StudentImportServiceImpl springCtorService = new StudentImportServiceImpl(
                userRepository, studentRepository, academicClassRepository, facultyRepository,
                passwordEncoder, transactionManager, TEST_INITIAL_CREDENTIAL
        );
        assertThat(springCtorService.generateImportTemplate()).isNotEmpty();

        StudentImportServiceImpl noFacultyRepoService = new StudentImportServiceImpl(
                userRepository, studentRepository, academicClassRepository,
                passwordEncoder, null, null, TEST_INITIAL_CREDENTIAL
        );
        byte[] missingFacultyRepoBytes = buildWorkbookWithCustomHeaders(headers8, List.<Object[]>of(
                new Object[]{"24520201", "No Faculty Repo", "", "", "BRANDNEW", "", "", "CNPM"}
        ));
        ImportStudentsResultResponse noRepoRes = noFacultyRepoService.importStudentsFromExcel(
                new MockMultipartFile("file", "no-repo.xlsx",
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                        missingFacultyRepoBytes)
        );
        assertThat(noRepoRes.getErrorCount()).isEqualTo(1);
        assertThat(noRepoRes.getErrors().get(0).getReason()).contains("chưa sẵn sàng tra cứu mã khoa");
    }

    @Test
    @DisplayName("previewStudentsFromExcel: Validate đầy đủ không ghi DB, hỗ trợ ngày số Excel, phát hiện trùng và kiểm tra lớp/khoa")
    void previewStudentsFromExcel_ValidatesWithoutPersisting() throws Exception {
        String[] headers8 = {"MSSV", "Họ tên", "Email", "SĐT", "Mã lớp", "Ngày sinh", "Giới tính", "Mã khoa"};
        Date excelDate = Date.from(LocalDate.of(2006, 5, 15).atStartOfDay(ZoneOffset.UTC).toInstant());
        when(facultyRepository.findByFacultyCodeIgnoreCase("CNPM")).thenReturn(Optional.of(faculty));
        when(facultyRepository.findByFacultyCodeIgnoreCase("NOFAC")).thenReturn(Optional.empty());

        byte[] bytes = buildWorkbookWithCustomHeaders(headers8, List.of(
                // Row 2: Hợp lệ, lớp có sẵn, ngày kiểu Date Excel
                new Object[]{"24529101", "Nguyễn Preview Một", "p1@gm.uit.edu.vn", "0901000001", "SE104.O11", excelDate, "Nam", "CNPM"},
                // Row 3: Trùng MSSV trong file
                new Object[]{"24529101", "Trùng MSSV", "p2@gm.uit.edu.vn", "0901000002", "SE104.O11", "2006-01-01", "Nữ", "CNPM"},
                // Row 4: Lớp mới hợp lệ (có Mã khoa tồn tại)
                new Object[]{"24529102", "Lớp Mới OK", "p3@gm.uit.edu.vn", "0901000003", "NEWCLS01", "2006-02-02", "Nam", "CNPM"},
                // Row 5: Lớp mới thiếu Mã khoa
                new Object[]{"24529103", "Thiếu Khoa", "p4@gm.uit.edu.vn", "", "NEWCLS02", "", "", ""},
                // Row 6: Lớp mới sai Mã khoa
                new Object[]{"24529104", "Sai Khoa", "p5@gm.uit.edu.vn", "", "NEWCLS03", "", "", "NOFAC"},
                // Row 7: Không có lớp (bỏ qua check lớp)
                new Object[]{"24529105", "Không Lớp", "", "", "", "", "", ""},
                // Row 8: Dòng trống (bỏ qua)
                new Object[]{"", "", "", "", "", "", "", ""}
        ));

        MockMultipartFile file = new MockMultipartFile(
                "file", "preview.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                bytes
        );

        var preview = studentImportService.previewStudentsFromExcel(file);

        assertThat(preview.getTotalRows()).isEqualTo(6);
        assertThat(preview.getValidCount()).isEqualTo(3);
        assertThat(preview.getErrorCount()).isEqualTo(3);
        assertThat(preview.getRows().get(0).isValid()).isTrue();
        assertThat(preview.getRows().get(0).getDateOfBirth()).isEqualTo("2006-05-15");
        assertThat(preview.getRows().get(1).isValid()).isFalse();
        assertThat(preview.getRows().get(1).getErrorReason()).contains("MSSV");
        assertThat(preview.getRows().get(2).isValid()).isTrue();
        assertThat(preview.getRows().get(3).getErrorReason()).contains("Mã khoa");
        assertThat(preview.getRows().get(4).getErrorReason()).contains("NOFAC");
        assertThat(preview.getRows().get(5).isValid()).isTrue();

        verify(userRepository, never()).save(any(User.class));
        verify(studentRepository, never()).save(any(Student.class));
        verify(academicClassRepository, never()).save(any(AcademicClass.class));
    }

    @Test
    @DisplayName("importStudentsFromRows: Import danh sách đã tinh chỉnh, bỏ qua dòng null, tách lỗi độc lập và báo lỗi list rỗng")
    void importStudentsFromRows_ProcessesValidAndErrorRowsIndependently() {
        assertThatThrownBy(() -> studentImportService.importStudentsFromRows(null))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> studentImportService.importStudentsFromRows(List.of()))
                .isInstanceOf(BadRequestException.class);

        when(academicClassRepository.findByClassCodeIgnoreCase("SE104.O11")).thenReturn(Optional.of(academicClass));

        var row1 = com.unicare.application.dto.ImportStudentRowDto.builder()
                .rowNumber(2)
                .studentCode("24529201")
                .fullName("Sinh Viên Hợp Lệ")
                .email("row1@gm.uit.edu.vn")
                .phoneNumber("0902000001")
                .classCode("SE104.O11")
                .dateOfBirth("2006-06-15")
                .gender("Nam")
                .facultyCode("CNPM")
                .build();
        var rowBad = com.unicare.application.dto.ImportStudentRowDto.builder()
                .studentCode("24529201")
                .fullName("Trùng MSSV")
                .email("bad@gm.uit.edu.vn")
                .build();
        var rowList = new java.util.ArrayList<com.unicare.application.dto.ImportStudentRowDto>();
        rowList.add(row1);
        rowList.add(null);
        rowList.add(rowBad);

        ImportStudentsResultResponse result = studentImportService.importStudentsFromRows(rowList);

        assertThat(result.getTotalRows()).isEqualTo(2);
        assertThat(result.getSuccessCount()).isEqualTo(1);
        assertThat(result.getErrorCount()).isEqualTo(1);
        assertThat(result.getErrors()).hasSize(1);
        assertThat(result.getErrors().get(0).getRowNumber()).isEqualTo(4);
        assertThat(result.getErrors().get(0).getReason()).contains("MSSV");
    }

    private byte[] buildWorkbookBytes(List<Object[]> rows) throws Exception {
        String[] headers = {"MSSV", "Họ tên", "Email", "SĐT", "Mã lớp", "Ngày sinh", "Giới tính"};
        return buildWorkbookWithCustomHeaders(headers, rows);
    }

    private byte[] buildWorkbookWithCustomHeaders(String[] headers, List<Object[]> rows) throws Exception {
        try (XSSFWorkbook wb = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("Import");
            if (headers != null) {
                Row header = sheet.createRow(0);
                for (int i = 0; i < headers.length; i++) {
                    header.createCell(i).setCellValue(headers[i]);
                }
            }

            CreationHelper helper = wb.getCreationHelper();
            CellStyle dateStyle = wb.createCellStyle();
            dateStyle.setDataFormat(helper.createDataFormat().getFormat("yyyy-MM-dd"));

            for (int r = 0; r < rows.size(); r++) {
                Row row = sheet.createRow(r + 1);
                Object[] data = rows.get(r);
                for (int c = 0; c < data.length; c++) {
                    Object val = data[c];
                    if (val instanceof Date d) {
                        Cell cell = row.createCell(c);
                        cell.setCellValue(d);
                        cell.setCellStyle(dateStyle);
                    } else if (val != null) {
                        row.createCell(c).setCellValue(String.valueOf(val));
                    }
                }
            }

            wb.write(out);
            return out.toByteArray();
        }
    }
}
