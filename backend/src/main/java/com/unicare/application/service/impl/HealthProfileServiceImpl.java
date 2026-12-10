/**
 * Lớp triển khai nghiệp vụ quản lý hồ sơ sức khỏe, thông tin cá nhân sinh viên, kiểm tra phân quyền và tự động tính BMI.
 */
package com.unicare.application.service.impl;

import com.unicare.application.dto.request.HealthProfileRequest;
import com.unicare.application.dto.request.StudentPersonalInfoRequest;
import com.unicare.application.dto.response.HealthInsuranceResponse;
import com.unicare.application.dto.response.HealthProfileResponse;
import com.unicare.application.dto.response.MedicalCheckupSummaryResponse;
import com.unicare.application.dto.response.StudentMedicalOverviewResponse;
import com.unicare.application.dto.response.StudentPersonalInfoResponse;
import com.unicare.application.service.HealthProfileService;
import com.unicare.common.exception.BadRequestException;
import com.unicare.common.exception.DuplicateResourceException;
import com.unicare.common.exception.ResourceNotFoundException;
import com.unicare.domain.entity.AcademicClass;
import com.unicare.domain.entity.HealthRecord;
import com.unicare.domain.entity.Student;
import com.unicare.domain.entity.User;
import com.unicare.domain.enums.BloodType;
import com.unicare.domain.enums.Role;
import com.unicare.domain.repository.AcademicClassRepository;
import com.unicare.domain.repository.HealthInsuranceRepository;
import com.unicare.domain.repository.HealthRecordRepository;
import com.unicare.domain.repository.MedicalCheckupRepository;
import com.unicare.domain.repository.StudentRepository;
import com.unicare.domain.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.List;

@Service
public class HealthProfileServiceImpl implements HealthProfileService {

    public static final String BMI_UNDERWEIGHT = "Gầy";
    public static final String BMI_NORMAL = "Bình thường";
    public static final String BMI_OVERWEIGHT = "Thừa cân";
    public static final String BMI_OBESE = "Béo phì";

    private final HealthRecordRepository healthRecordRepository;
    private final UserRepository userRepository;
    private final StudentRepository studentRepository;
    private final AcademicClassRepository academicClassRepository;
    private final HealthInsuranceRepository healthInsuranceRepository;
    private final MedicalCheckupRepository medicalCheckupRepository;

    public HealthProfileServiceImpl(
            HealthRecordRepository healthRecordRepository,
            UserRepository userRepository,
            StudentRepository studentRepository) {
        this(healthRecordRepository, userRepository, studentRepository, null, null, null);
    }

    public HealthProfileServiceImpl(
            HealthRecordRepository healthRecordRepository,
            UserRepository userRepository,
            StudentRepository studentRepository,
            AcademicClassRepository academicClassRepository) {
        this(healthRecordRepository, userRepository, studentRepository, academicClassRepository, null, null);
    }

    @Autowired
    public HealthProfileServiceImpl(
            HealthRecordRepository healthRecordRepository,
            UserRepository userRepository,
            StudentRepository studentRepository,
            AcademicClassRepository academicClassRepository,
            HealthInsuranceRepository healthInsuranceRepository,
            MedicalCheckupRepository medicalCheckupRepository) {
        this.healthRecordRepository = healthRecordRepository;
        this.userRepository = userRepository;
        this.studentRepository = studentRepository;
        this.academicClassRepository = academicClassRepository;
        this.healthInsuranceRepository = healthInsuranceRepository;
        this.medicalCheckupRepository = medicalCheckupRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<StudentPersonalInfoResponse> searchStudentsForDoctor(String currentUsername, String keyword) {
        if (currentUsername == null || currentUsername.isBlank()) {
            throw new AccessDeniedException("Yêu cầu đăng nhập để thực hiện thao tác này");
        }

        User currentUser = userRepository.findByUsername(currentUsername.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản đang đăng nhập: " + currentUsername));

        if (currentUser.getRole() != Role.NHAN_VIEN_Y_TE && currentUser.getRole() != Role.BAN_QUAN_LY) {
            throw new AccessDeniedException("Chỉ Chuyên gia tâm lý hoặc Phòng CTSV mới có quyền tra cứu danh sách sinh viên");
        }

        String cleanKeyword = keyword != null ? keyword.trim() : "";
        List<Student> students = studentRepository.searchStudentsByKeyword(cleanKeyword);
        if (students == null || students.isEmpty()) {
            return Collections.emptyList();
        }

        return students.stream()
                .limit(20)
                .map(s -> StudentPersonalInfoResponse.fromEntities(s.getUser(), s))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public StudentMedicalOverviewResponse getStudentMedicalOverview(String currentUsername, Long targetStudentId) {
        if (currentUsername == null || currentUsername.isBlank()) {
            throw new AccessDeniedException("Yêu cầu đăng nhập để thực hiện thao tác này");
        }

        User currentUser = userRepository.findByUsername(currentUsername.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản đang đăng nhập: " + currentUsername));

        if (currentUser.getRole() != Role.NHAN_VIEN_Y_TE && currentUser.getRole() != Role.BAN_QUAN_LY) {
            throw new AccessDeniedException("Chỉ Chuyên gia tâm lý hoặc Phòng CTSV mới có quyền tra cứu hồ sơ tổng hợp của sinh viên");
        }

        if (targetStudentId == null) {
            throw new BadRequestException("Vui lòng truyền mã ID sinh viên (studentId) để tra cứu hồ sơ tổng hợp");
        }

        User targetStudent = userRepository.findById(targetStudentId)
                .or(() -> userRepository.findByUsername(String.valueOf(targetStudentId)))
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy sinh viên với mã ID/MSSV: " + targetStudentId));

        if (targetStudent.getRole() != Role.SINH_VIEN) {
            throw new BadRequestException("Tài khoản mục tiêu (ID: " + targetStudentId + ") không phải là sinh viên");
        }

        Long studentId = targetStudent.getId();

        Student student = studentRepository.findByIdWithDetails(studentId)
                .or(() -> studentRepository.findById(studentId))
                .orElse(null);

        StudentPersonalInfoResponse studentInfo = StudentPersonalInfoResponse.fromEntities(targetStudent, student);

        HealthProfileResponse healthProfile = healthRecordRepository.findByStudentId(studentId)
                .map(HealthProfileResponse::fromEntity)
                .orElse(null);

        HealthInsuranceResponse healthInsurance = healthInsuranceRepository != null
                ? healthInsuranceRepository.findByStudentIdWithDetails(studentId)
                        .or(() -> healthInsuranceRepository.findByStudentId(studentId))
                        .map(HealthInsuranceResponse::fromEntity)
                        .orElse(null)
                : null;

        List<MedicalCheckupSummaryResponse> previousCheckups = medicalCheckupRepository != null
                ? medicalCheckupRepository.findByStudentIdWithDetailsOrderByCreatedAtDesc(studentId)
                        .stream()
                        .map(MedicalCheckupSummaryResponse::fromEntity)
                        .toList()
                : Collections.emptyList();

        return new StudentMedicalOverviewResponse(
                studentInfo,
                healthProfile,
                healthInsurance,
                previousCheckups
        );
    }

    @Override
    @Transactional(readOnly = true)
    public HealthProfileResponse getHealthProfile(String currentUsername, Long targetStudentId) {
        User targetStudent = resolveAndAuthorizeTargetStudent(currentUsername, targetStudentId, true);

        return healthRecordRepository.findByStudentId(targetStudent.getId())
                .map(HealthProfileResponse::fromEntity)
                .orElse(null);
    }

    @Override
    @Transactional
    public HealthProfileResponse upsertHealthProfile(
            String currentUsername,
            Long targetStudentId,
            HealthProfileRequest request) {
        if (request == null) {
            throw new BadRequestException("Dữ liệu hồ sơ sức khỏe không được để trống");
        }

        Long effectiveStudentId = targetStudentId != null ? targetStudentId : request.getStudentId();
        User targetStudent = resolveAndAuthorizeTargetStudent(currentUsername, effectiveStudentId, false);

        validatePhysicalMetrics(request.getHeight(), request.getWeight());
        String normalizedBloodType = normalizeAndValidateBloodType(request.getBloodType());

        double bmiValue = calculateBmi(request.getHeight(), request.getWeight());
        String bmiClassification = classifyBmi(bmiValue);

        Student student = resolveOrCreateStudent(targetStudent);

        HealthRecord record = healthRecordRepository.findByStudentId(student.getId())
                .orElseGet(() -> {
                    HealthRecord newRecord = new HealthRecord();
                    newRecord.setStudent(student);
                    return newRecord;
                });

        record.setStudent(student);
        record.setHeight(BigDecimal.valueOf(request.getHeight()).setScale(1, RoundingMode.HALF_UP));
        record.setWeight(BigDecimal.valueOf(request.getWeight()).setScale(1, RoundingMode.HALF_UP));
        record.setBloodType(normalizedBloodType);
        record.setBmi(BigDecimal.valueOf(bmiValue).setScale(1, RoundingMode.HALF_UP));
        record.setBmiClassification(bmiClassification);
        record.setAllergies(cleanText(request.getAllergies()));
        record.setUnderlyingDiseases(cleanText(request.getUnderlyingDiseases()));
        record.setVaccinationHistory(cleanText(request.getVaccinationHistory()));
        if (request.getMedicalHistory() != null) {
            record.setMedicalHistory(cleanText(request.getMedicalHistory()));
        }
        record.setUpdatedAt(OffsetDateTime.now());

        HealthRecord savedRecord = healthRecordRepository.save(record);
        return HealthProfileResponse.fromEntity(savedRecord);
    }

    @Override
    @Transactional(readOnly = true)
    public StudentPersonalInfoResponse getStudentPersonalInfo(String currentUsername, Long targetStudentId) {
        User targetUser = resolveAndAuthorizeTargetStudent(currentUsername, targetStudentId, true);
        Student student = studentRepository.findByIdWithDetails(targetUser.getId())
                .or(() -> studentRepository.findById(targetUser.getId()))
                .orElse(null);

        return StudentPersonalInfoResponse.fromEntities(targetUser, student);
    }

    @Override
    @Transactional
    public StudentPersonalInfoResponse updateStudentPersonalInfo(
            String currentUsername,
            Long targetStudentId,
            StudentPersonalInfoRequest request) {
        if (request == null) {
            throw new BadRequestException("Dữ liệu thông tin cá nhân không được để trống");
        }

        User targetUser = resolveAndAuthorizeTargetStudent(currentUsername, targetStudentId, false);
        Student student = studentRepository.findByIdWithDetails(targetUser.getId())
                .orElseGet(() -> resolveOrCreateStudent(targetUser));

        if (request.getFullName() != null) {
            String cleanName = request.getFullName().trim();
            if (cleanName.isEmpty()) {
                throw new BadRequestException("Họ và tên không được để trống");
            }
            if (cleanName.length() > 100) {
                throw new BadRequestException("Họ và tên không được vượt quá 100 ký tự");
            }
            targetUser.setFullName(cleanName);
        }

        if (request.getEmail() != null) {
            String cleanEmail = request.getEmail().trim();
            if (cleanEmail.isEmpty()) {
                targetUser.setEmail(null);
            } else {
                if (cleanEmail.length() > 100 || !cleanEmail.contains("@")) {
                    throw new BadRequestException("Định dạng email không hợp lệ");
                }
                if (userRepository.existsByEmailIgnoreCaseAndIdNot(cleanEmail, targetUser.getId())) {
                    throw new DuplicateResourceException("Email '" + cleanEmail + "' đã được sử dụng bởi tài khoản khác.");
                }
                targetUser.setEmail(cleanEmail);
            }
        }

        if (request.getPhoneNumber() != null) {
            String cleanPhone = request.getPhoneNumber().trim();
            if (cleanPhone.isEmpty()) {
                targetUser.setPhoneNumber(null);
            } else {
                if (cleanPhone.length() > 15) {
                    throw new BadRequestException("Số điện thoại không được vượt quá 15 ký tự");
                }
                targetUser.setPhoneNumber(cleanPhone);
            }
        }

        if (request.getDateOfBirth() != null) {
            if (request.getDateOfBirth().isAfter(LocalDate.now())) {
                throw new BadRequestException("Ngày sinh không được lớn hơn ngày hiện tại");
            }
            student.setDateOfBirth(request.getDateOfBirth());
        }

        if (request.getGender() != null) {
            String cleanGender = request.getGender().trim();
            if (cleanGender.isEmpty()) {
                student.setGender(null);
            } else {
                if (cleanGender.length() > 10) {
                    throw new BadRequestException("Giới tính không được vượt quá 10 ký tự");
                }
                student.setGender(cleanGender);
            }
        }

        if (academicClassRepository != null) {
            if (request.getClassId() != null) {
                AcademicClass academicClass = academicClassRepository.findById(request.getClassId())
                        .orElseThrow(() -> new ResourceNotFoundException(
                                "Không tìm thấy lớp học với mã ID: " + request.getClassId()));
                student.setAcademicClass(academicClass);
            } else if (request.getClassCode() != null && !request.getClassCode().isBlank()) {
                String cleanClassCode = request.getClassCode().trim();
                AcademicClass academicClass = academicClassRepository.findByClassCodeIgnoreCase(cleanClassCode)
                        .orElseThrow(() -> new ResourceNotFoundException(
                                "Không tìm thấy lớp học với mã lớp: " + cleanClassCode));
                student.setAcademicClass(academicClass);
            }
        }

        User savedUser = userRepository.save(targetUser);
        student.setUser(savedUser);
        Student savedStudent = studentRepository.save(student);

        return StudentPersonalInfoResponse.fromEntities(savedUser, savedStudent);
    }

    @Override
    public double calculateBmi(double heightCm, double weightKg) {
        validatePhysicalMetrics(heightCm, weightKg);
        double heightMeters = heightCm / 100.0;
        double rawBmi = weightKg / (heightMeters * heightMeters);
        return BigDecimal.valueOf(rawBmi)
                .setScale(1, RoundingMode.HALF_UP)
                .doubleValue();
    }

    @Override
    public String classifyBmi(double bmi) {
        double roundedBmi = BigDecimal.valueOf(bmi)
                .setScale(1, RoundingMode.HALF_UP)
                .doubleValue();
        if (roundedBmi < 18.5) {
            return BMI_UNDERWEIGHT;
        }
        if (roundedBmi < 25.0) {
            return BMI_NORMAL;
        }
        if (roundedBmi < 30.0) {
            return BMI_OVERWEIGHT;
        }
        return BMI_OBESE;
    }

    private Student resolveOrCreateStudent(User user) {
        return studentRepository.findById(user.getId())
                .orElseGet(() -> {
                    Student newStudent = new Student(user.getId(), user, user.getUsername(), null);
                    return studentRepository.save(newStudent);
                });
    }

    private User resolveAndAuthorizeTargetStudent(String currentUsername, Long targetStudentId, boolean allowManagerReadOnly) {
        if (currentUsername == null || currentUsername.isBlank()) {
            throw new AccessDeniedException("Yêu cầu đăng nhập để thực hiện thao tác này");
        }

        User currentUser = userRepository.findByUsername(currentUsername.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản đang đăng nhập: " + currentUsername));

        if (currentUser.getRole() == Role.SINH_VIEN) {
            if (targetStudentId != null && !isMatchingStudentIdentity(currentUser, targetStudentId)) {
                throw new AccessDeniedException("Sinh viên chỉ được phép xem và cập nhật hồ sơ sức khỏe của chính mình");
            }
            return currentUser;
        }

        if (currentUser.getRole() == Role.NHAN_VIEN_Y_TE) {
            if (targetStudentId == null) {
                throw new BadRequestException("Chuyên gia tâm lý vui lòng truyền mã ID sinh viên (studentId) để xem hoặc cập nhật hồ sơ sức khỏe");
            }
            return resolveStudentUserByIdOrCode(targetStudentId);
        }

        if (currentUser.getRole() == Role.BAN_QUAN_LY) {
            if (!allowManagerReadOnly) {
                throw new AccessDeniedException("Phòng CTSV / Ban quản lý chỉ có quyền xem, không được phép chỉnh sửa hồ sơ sức khỏe của sinh viên");
            }
            if (targetStudentId == null) {
                throw new BadRequestException("Phòng CTSV vui lòng truyền mã ID sinh viên (studentId) để xem hồ sơ");
            }
            return resolveStudentUserByIdOrCode(targetStudentId);
        }

        throw new AccessDeniedException("Bạn không có quyền truy cập hồ sơ sức khỏe của sinh viên");
    }

    private User resolveStudentUserByIdOrCode(Long targetStudentId) {
        User targetStudent = userRepository.findById(targetStudentId)
                .or(() -> userRepository.findByUsername(String.valueOf(targetStudentId)))
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy sinh viên với mã ID/MSSV: " + targetStudentId));
        if (targetStudent.getRole() != Role.SINH_VIEN) {
            throw new BadRequestException("Tài khoản mục tiêu (ID: " + targetStudentId + ") không phải là sinh viên");
        }
        return targetStudent;
    }

    private boolean isMatchingStudentIdentity(User student, Long targetStudentId) {
        if (targetStudentId.equals(student.getId())) {
            return true;
        }
        return String.valueOf(targetStudentId).equalsIgnoreCase(student.getUsername());
    }

    private void validatePhysicalMetrics(Double height, Double weight) {
        if (height == null || height <= 0) {
            throw new BadRequestException("Chiều cao phải lớn hơn 0");
        }
        if (weight == null || weight <= 0) {
            throw new BadRequestException("Cân nặng phải lớn hơn 0");
        }
        if (height > 300.0) {
            throw new BadRequestException("Chiều cao không hợp lệ (tối đa 300 cm)");
        }
        if (weight > 500.0) {
            throw new BadRequestException("Cân nặng không hợp lệ (tối đa 500 kg)");
        }
    }

    private String normalizeAndValidateBloodType(String bloodType) {
        if (bloodType == null || bloodType.isBlank()) {
            return null;
        }
        String normalized = bloodType.trim().toUpperCase();
        if (!BloodType.isValid(normalized)) {
            throw new BadRequestException("Nhóm máu chỉ chấp nhận các giá trị: A, B, AB, O");
        }
        return normalized;
    }

    private String cleanText(String text) {
        return text == null ? null : text.trim();
    }
}
