package com.unicare.application.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * DTO đại diện cho một dòng sinh viên trong bước xem trước / chỉnh sửa khi Import Excel.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class ImportStudentRowDto {

    private Integer rowNumber;
    private String studentCode;
    private String fullName;
    private String email;
    private String phoneNumber;
    private String classCode;
    private String dateOfBirth;
    private String gender;
    private String facultyCode;
    private boolean valid;
    private String errorReason;
}
