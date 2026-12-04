package com.unicare.application.dto.request;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.util.List;

/**
 * DTO nhận yêu cầu tạo/cập nhật thông báo diện rộng của Phòng CTSV / Ban quản lý (UC-12.A).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class BroadcastNotificationRequest {

    @NotBlank(message = "Tiêu đề thông báo không được để trống")
    @Size(max = 200, message = "Tiêu đề thông báo không được vượt quá 200 ký tự")
    private String title;

    @NotBlank(message = "Nội dung thông báo không được để trống")
    private String content;

    @Size(max = 50, message = "Chủ đề thông báo không được vượt quá 50 ký tự")
    private String topic;

    @NotBlank(message = "Phạm vi gửi thông báo (targetScope) không được để trống")
    @JsonAlias({"target_scope"})
    private String targetScope;

    @JsonAlias({"faculty_ids"})
    private List<Integer> facultyIds;

    private String status;
}
