package com.unicare.presentation.controller;

import com.unicare.application.dto.request.CreateUserRequest;
import com.unicare.application.dto.request.UpdateUserRequest;
import com.unicare.application.dto.request.UpdateUserStatusRequest;
import com.unicare.application.dto.ImportStudentRowDto;
import com.unicare.application.dto.response.ImportStudentsPreviewResponse;
import com.unicare.application.dto.response.ImportStudentsResultResponse;
import com.unicare.application.dto.response.UserResponse;
import com.unicare.application.service.StudentImportService;
import com.unicare.application.service.UserService;
import com.unicare.common.response.ApiResponse;
import com.unicare.domain.enums.Role;
import com.unicare.domain.enums.UserStatus;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasRole('BAN_QUAN_LY')")
public class AdminUserController {

    private static final MediaType EXCEL_MEDIA_TYPE = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    );

    private final UserService userService;
    private final StudentImportService studentImportService;

    public AdminUserController(UserService userService) {
        this(userService, null);
    }

    @Autowired
    public AdminUserController(UserService userService, StudentImportService studentImportService) {
        this.userService = userService;
        this.studentImportService = studentImportService;
    }

    /**
     * Lấy danh sách tài khoản, hỗ trợ tìm kiếm và lọc
     * GET /api/admin/users
     */
    @GetMapping
    public ResponseEntity<ApiResponse<List<UserResponse>>> getUsers(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Role role,
            @RequestParam(required = false) UserStatus status
    ) {
        List<UserResponse> users = userService.getUsers(search, role, status);
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách tài khoản thành công", users));
    }

    /**
     * Xem thông tin chi tiết một tài khoản
     * GET /api/admin/users/{id}
     */
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<UserResponse>> getUserById(@PathVariable Long id) {
        UserResponse user = userService.getUserById(id);
        return ResponseEntity.ok(ApiResponse.success(user));
    }

    /**
     * Tạo tài khoản mới (mật khẩu mặc định: UniCare@123)
     * POST /api/admin/users
     */
    @PostMapping
    public ResponseEntity<ApiResponse<UserResponse>> createUser(
            @Valid @RequestBody CreateUserRequest request
    ) {
        UserResponse newUser = userService.createUser(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Thêm tài khoản thành công", newUser));
    }

    /**
     * Cập nhật thông tin tài khoản (Họ tên, Vai trò)
     * PUT /api/admin/users/{id}
     */
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<UserResponse>> updateUser(
            @PathVariable Long id,
            @Valid @RequestBody UpdateUserRequest request,
            Principal principal
    ) {
        String currentUsername = principal != null ? principal.getName() : "";
        UserResponse updatedUser = userService.updateUser(id, request, currentUsername);
        return ResponseEntity.ok(ApiResponse.success("Cập nhật tài khoản thành công", updatedUser));
    }

    /**
     * Khóa hoặc Mở khóa tài khoản thủ công (ACTIVE / LOCKED)
     * PATCH /api/admin/users/{id}/status
     */
    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<UserResponse>> updateUserStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateUserStatusRequest request,
            Principal principal
    ) {
        String currentUsername = principal != null ? principal.getName() : "";
        UserResponse updatedUser = userService.updateUserStatus(id, request, currentUsername);
        String actionDesc = request.getStatus() == UserStatus.LOCKED ? "Khóa" : "Mở khóa";
        return ResponseEntity.ok(ApiResponse.success(actionDesc + " tài khoản thành công", updatedUser));
    }

    /**
     * Cấp lại mật khẩu mặc định (UniCare@123)
     * POST /api/admin/users/{id}/reset-password
     */
    @PostMapping("/{id}/reset-password")
    public ResponseEntity<ApiResponse<Void>> resetPassword(@PathVariable Long id) {
        userService.resetPassword(id);
        return ResponseEntity.ok(ApiResponse.success("Đã cấp lại mật khẩu mặc định thành công", null));
    }

    /**
     * Import danh sách sinh viên đầu khóa từ file Excel (.xlsx)
     * POST /api/admin/users/import-excel
     */
    @PostMapping(value = "/import-excel", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<ImportStudentsResultResponse>> importStudentsFromExcel(
            @RequestParam("file") MultipartFile file
    ) {
        ImportStudentsResultResponse result = studentImportService.importStudentsFromExcel(file);
        String message = String.format(
                "Import hoàn tất: %d/%d dòng thành công, %d dòng lỗi",
                result.getSuccessCount(), result.getTotalRows(), result.getErrorCount()
        );
        return ResponseEntity.ok(ApiResponse.success(message, result));
    }

    /**
     * Xem trước & validate dữ liệu file Excel (.xlsx) trước khi import chính thức (không ghi DB).
     * POST /api/admin/users/import-preview
     */
    @PostMapping(value = "/import-preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<ImportStudentsPreviewResponse>> previewStudentsFromExcel(
            @RequestParam("file") MultipartFile file
    ) {
        ImportStudentsPreviewResponse preview = studentImportService.previewStudentsFromExcel(file);
        String message = String.format(
                "Đã đọc %d dòng: %d hợp lệ, %d dòng cần kiểm tra",
                preview.getTotalRows(), preview.getValidCount(), preview.getErrorCount()
        );
        return ResponseEntity.ok(ApiResponse.success(message, preview));
    }

    /**
     * Import danh sách sinh viên từ dữ liệu đã xem trước và tinh chỉnh.
     * POST /api/admin/users/import-rows
     */
    @PostMapping("/import-rows")
    public ResponseEntity<ApiResponse<ImportStudentsResultResponse>> importStudentsFromRows(
            @RequestBody List<ImportStudentRowDto> rows
    ) {
        ImportStudentsResultResponse result = studentImportService.importStudentsFromRows(rows);
        String message = String.format(
                "Import hoàn tất: %d/%d dòng thành công, %d dòng lỗi",
                result.getSuccessCount(), result.getTotalRows(), result.getErrorCount()
        );
        return ResponseEntity.ok(ApiResponse.success(message, result));
    }

    /**
     * Tải xuống file Excel mẫu (.xlsx) chuẩn 8 cột để import danh sách sinh viên
     * GET /api/admin/users/import-template
     */
    @GetMapping("/import-template")
    public ResponseEntity<byte[]> downloadImportTemplate() {
        byte[] bytes = studentImportService.generateImportTemplate();
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(EXCEL_MEDIA_TYPE);
        headers.setContentDisposition(
                ContentDisposition.attachment()
                        .filename("UniCare_Mau_Import_SinhVien.xlsx", StandardCharsets.UTF_8)
                        .build()
        );
        return ResponseEntity.ok().headers(headers).body(bytes);
    }
}
