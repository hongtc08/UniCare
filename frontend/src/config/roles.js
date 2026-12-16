export const ROLE_LABELS = {
  SINH_VIEN: "Sinh viên",
  NHAN_VIEN_Y_TE: "Chuyên gia tâm lý",
  BAN_QUAN_LY: "Phòng CTSV / Ban quản lý",
};

export const ROLE_HOME = {
  SINH_VIEN: "/dashboard",
  NHAN_VIEN_Y_TE: "/medical-list",
  BAN_QUAN_LY: "/dashboard",
};

export const roleOptions = Object.entries(ROLE_LABELS).map(
  ([value, label]) => ({ value, label }),
);
