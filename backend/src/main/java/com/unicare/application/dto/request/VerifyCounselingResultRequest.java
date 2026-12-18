package com.unicare.application.dto.request;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Request body khi Phòng CTSV xác nhận đã tiếp nhận kết quả buổi tư vấn tâm lý.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VerifyCounselingResultRequest {

    @Size(max = 1000, message = "Ghi chú tiếp nhận của Phòng CTSV không được vượt quá 1000 ký tự")
    private String ctsvNote;
}
