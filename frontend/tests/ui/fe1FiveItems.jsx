// Isolated browser fixture. All reads and writes stay in memory; no live API.
import { createRoot } from "react-dom/client";
import App from "../../src/App";
import TransferReferralPrintModal from "../../src/components/checkup/TransferReferralPrintModal";
import axiosClient from "../../src/api/axiosClient";
import { todayInVietnam } from "../../src/utils/appointments";
import "../../src/global.css";
import "../../src/App.css";
import "../../src/styles/spatialGlass.css";

const params = new URLSearchParams(location.search);
const scenario = params.get("scenario") || "normal";
const today = todayInVietnam();
const yesterday = todayInVietnam(new Date(Date.now()-86400000));
const user = {username:"QA_FE1",fullName:"Sinh viên kiểm thử",role:"SINH_VIEN",userId:9001};
localStorage.setItem("user",JSON.stringify(user));
localStorage.setItem("role",user.role);
localStorage.setItem("token",`test.${btoa(JSON.stringify({sub:user.username,role:user.role,userId:9001,exp:Math.floor(Date.now()/1000)+86400}))}.test`);
window.__fe1QA = {calls:[],historyFailures:scenario === "results-error" ? 1 : 0,printFailures:scenario === "result-print-error" ? 1 : 0};
const scores = {studyPressure:5,financialPressure:2,familyPressure:1,socialPressure:3,healthSleepPressure:4,futurePressure:null};
let logs = scenario === "empty" ? [] : [
  {id:11,logDate:yesterday,moodLevel:3,notes:"Dữ liệu kiểm thử khía cạnh cuộc sống",...scores},
  {id:12,logDate:todayInVietnam(new Date(Date.now()-2*86400000)),moodLevel:4,notes:"Nhật ký cũ chưa có điểm áp lực"},
];
const base = {status:"COMPLETED",checkupType:"PSYCHOLOGICAL",shiftDate:yesterday,doctorName:"Chuyên gia kiểm thử",symptoms:"Nội dung tình trạng đã duyệt",diagnosisNotes:"Nhận xét tư vấn đã duyệt",treatmentSuggestions:"Giữ lịch ngủ đều đặn",schoolSupportSuggestion:"Hỗ trợ điều chỉnh lịch học",transferRecord:{id:5,recordCode:"QA-PDX-005",targetHospital:"Cơ sở kiểm thử",transferReason:"Đánh giá chuyên sâu",currentCondition:"Nội dung đã duyệt",transferredAt:yesterday}};
const records = [
  {...base,id:101,appointmentId:7,checkupCode:"QA-TV-101",ctsvVerified:true},
  {...base,id:102,appointmentId:8,checkupCode:"QA-TV-102",ctsvVerified:false,diagnosisNotes:"SECRET_PENDING_CLINICAL",schoolSupportSuggestion:"SECRET_PENDING_SCHOOL",transferRecord:{transferReason:"SECRET_PENDING_TRANSFER"}},
  {...base,id:103,appointmentId:9,checkupCode:"QA-TV-103",ctsvVerified:null,diagnosisNotes:"SECRET_NULL_CLINICAL"},
  {...base,id:104,appointmentId:10,checkupCode:"QA-TV-104",ctsvVerified:undefined,diagnosisNotes:"SECRET_ABSENT_CLINICAL"},
];
if (scenario.startsWith("result-")) {
  Object.assign(records[0], {
    doctorName: "Nguyễn Minh Anh",
    doctorTitle: "ThS.",
    symptoms: "Áp lực học tập và khó ngủ trong giai đoạn chuẩn bị thi.",
    diagnosisNotes: "Sinh viên chia sẻ cảm giác quá tải khi nhiều bài tập và lịch thi đến cùng lúc. Trong buổi trao đổi, sinh viên đã nhận diện được những thời điểm dễ căng thẳng và các nguồn hỗ trợ sẵn có.\n\nHai bên thống nhất bắt đầu từ việc sắp xếp lại những việc cần ưu tiên, đồng thời theo dõi giấc ngủ và mức độ áp lực trong tuần tới.",
    treatmentSuggestions: "Chia công việc thành những phần nhỏ, chọn một việc ưu tiên cho mỗi buổi học.\n\nDành thời gian nghỉ giữa các buổi và duy trì giờ ngủ tương đối ổn định. Ghi lại cảm xúc khi bạn thấy cần.",
    followUpRecommendation: "Trao đổi lại sau hai tuần để cùng xem những thay đổi trong sinh hoạt và học tập.",
    schoolSupportSuggestion: "Kết nối với cố vấn học tập để trao đổi về kế hoạch học và khối lượng môn trong thời gian tới.",
    transferRecord: { ...base.transferRecord, targetHospital: "Phòng tư vấn tâm lý — Cơ sở kiểm thử", transferReason: "Đánh giá thêm về khó khăn giấc ngủ theo trao đổi trong buổi tư vấn.", currentCondition: "Căng thẳng liên quan đến lịch học và thi." },
  });
  if (scenario === "result-empty") for (const field of ["symptoms", "diagnosisNotes", "treatmentSuggestions", "followUpRecommendation", "schoolSupportSuggestion", "doctorName", "transferRecord"]) records[0][field] = null;
  if (scenario === "result-no-transfer") records[0].transferRecord = null;
  if (scenario === "result-long") records[0].diagnosisNotes = Array(10).fill(records[0].diagnosisNotes).join("\n\n") + "\n" + "Nội_dung_dài_".repeat(80);
}
axiosClient.defaults.adapter = async(config) => {
  window.__fe1QA.calls.push({url:config.url,method:config.method,payload:config.data instanceof FormData ? "multipart" : typeof config.data === "string" ? JSON.parse(config.data) : config.data,params:config.params});
  const fail = (message) => {const error = new Error(message);error.config=config;throw error;};
  await new Promise(resolve=>setTimeout(resolve,scenario === "loading" ? 1800 : 50));
  let data;
  if(config.url.startsWith("/notifications")) data=[];
  else if(config.url === "/mental-health/mood-logs") {
    if(scenario === "mood-error") fail("Không tải được dữ liệu kiểm thử.");
    if(config.method === "post" || config.method === "put") {
      const payload=JSON.parse(config.data);const id=config.method === "post"?25:Number(config.url.split("/").at(-1));
      data={id,logDate:today,...payload};logs=[...logs.filter(x=>x.id!==id),data];
    } else {
      const selectedDate=config.params?.date || today;
      const start=new Date(`${selectedDate}T12:00:00+07:00`);
      if(config.params?.period === "MONTH") start.setDate(1); else start.setDate(start.getDate()-6);
      const fromDate=todayInVietnam(start);
      data={period:config.params?.period,fromDate,toDate:selectedDate,logs:logs.filter(x=>x.logDate>=fromDate && x.logDate<=selectedDate)};
    }
  }
  else if(config.url.startsWith("/mental-health/mood-logs/") && config.method === "put") {const payload=JSON.parse(config.data);const id=Number(config.url.split("/").at(-1));data={...logs.find(x=>x.id===id),...payload};logs=logs.map(x=>x.id===id?data:x);}
  else if(config.url === "/medical-records/101/transfer/print") {
    if(window.__fe1QA.printFailures-- > 0) fail("Không tải được bản in kiểm thử. Hãy thử lại.");
    data={...records[0],...records[0].transferRecord,checkupId:101,checkupCode:records[0].checkupCode,studentName:"Sinh viên kiểm thử",studentCode:"QA9001",dateOfBirth:"2005-01-01",gender:"Nữ",className:"SE.QA",facultyName:"Khoa kiểm thử",studentPhone:"0901234567",insuranceCardNumber:"1234567890",insuranceInitialHospital:"Trạm y tế kiểm thử",insuranceEffectiveDate:"2026-01-01",insuranceExpirationDate:"2027-12-31",height:165,weight:55,bmi:20.2,bloodType:"O",staffCode:"QA-CG01",transferredAt:records[0].transferRecord?.transferredAt || yesterday};
  }
  else if(config.url === "/student/medical-history") {
    if(window.__fe1QA.historyFailures-- > 0) fail("Mất kết nối kiểm thử.");
    data=scenario === "empty"?[]:records;
  }
  else if(config.url === "/appointments/my-appointments") data=records.map(x=>({id:x.appointmentId,appointmentCode:`QA-LH-${x.appointmentId}`,status:"COMPLETED",shiftDate:yesterday,startTime:"09:00:00",endTime:"09:30:00",shiftType:"TU_VAN_TAM_LY",doctorName:x.doctorName,room:"Phòng kiểm thử"}));
  else if(config.url === "/health-profile") data={height:165,weight:55,bloodType:"O"};
  else if(config.url === "/health-profile/personal-info") data={studentId:9001,fullName:user.fullName,studentCode:"QA9001",dateOfBirth:"2005-01-01",phone:"0901234567",gender:"FEMALE"};
  else if(config.url === "/health-insurances/extract-from-image") {
    if(scenario === "ocr-error") fail("AI chưa đọc được chữ trên ảnh kiểm thử.");
    data={cardNumber:["ocr-12-digit", "ocr-cccd"].includes(scenario)?"012345678901":"SV4790123456789",effectiveDate:"2027-01-01",expirationDate:scenario === "ocr-partial"?null:"2027-12-31",initialHospital:"Trạm y tế kiểm thử",issueAt:scenario === "ocr-partial"?null:"BHXH kiểm thử"};
  }
  else if(config.url === "/health-insurances/card-image") {
    if(scenario === "upload-error") fail("Không lưu được ảnh kiểm thử.");
    data={secureUrl:"/tests/ui/test-card.svg"};
  }
  else if(config.url === "/health-insurances") data=config.method === "get" ? [{id:1,studentId:9001,cardNumber:"1234567890",effectiveDate:"2026-01-01",expirationDate:"2026-12-31",initialHospital:"Nơi cũ",issueAt:"Nơi cấp cũ"}] : {id:1,...JSON.parse(config.data)};
  else if(config.url === "/health-insurances/1") data={id:1,...JSON.parse(config.data)};
  else if(config.url === "/mental-health/dass21/history") data={scoreTrend:[],results:[]};
  else throw new Error(`Unexpected fixture API: ${config.method} ${config.url}`);
  return {data:{success:true,data},status:200,statusText:"OK",headers:{},config};
};
window.history.replaceState({},"",params.get("route") || "/mental-health?tab=journal");
if (params.get("openResult") === "1") {
  const observer = new MutationObserver(() => {
    const button = [...document.querySelectorAll("button")].find((element) => element.textContent.trim() === "Xem kết quả");
    if (button) { observer.disconnect(); button.focus(); button.click(); }
  });
  observer.observe(document.getElementById("root"), { childList: true, subtree: true });
}
createRoot(document.getElementById("root")).render(params.get("legacyPrint") === "1" ? <TransferReferralPrintModal isOpen checkupId={101} onClose={() => { window.__fe1QA.legacyClosed = true; }} /> : <App/>);
