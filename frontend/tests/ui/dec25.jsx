// Isolated fixture: every API request is handled in memory, including mutations.
import { createRoot } from "react-dom/client";
import App from "../../src/App";
import axiosClient from "../../src/api/axiosClient";
import { todayInVietnam } from "../../src/utils/appointments";
import "../../src/global.css";
import "../../src/App.css";

const params = new URLSearchParams(location.search);
const role = params.get("role") || "SINH_VIEN";
const scenario = params.get("scenario") || "";
const user = {username:"QA001",fullName:"Người dùng kiểm thử",role,userId:9001};
if (role === "guest") { ["user","token","role"].forEach(key=>localStorage.removeItem(key)); }
else {
  localStorage.setItem("user", JSON.stringify(user));
  localStorage.setItem("token", `test.${btoa(JSON.stringify({sub:user.username,role,userId:user.userId,exp:Math.floor(Date.now()/1000)+86400}))}.test`);
}
const date=todayInVietnam(new Date(Date.now()+2*86400000));
const student={studentId:1,fullName:"Sinh viên kiểm thử",studentName:"Sinh viên kiểm thử",studentCode:"QA9001",classCode:"SE.QA",className:"SE.QA",facultyName:"Khoa kiểm thử",gender:"Nam",dateOfBirth:"2004-01-01",email:"",phoneNumber:"0901234567"};
const health=scenario === "missing" ? {height:"Chưa đo",weight:"--",bmi:"--"} : {height:170,weight:65,bmi:22.5,bloodType:"O",bmiClassification:"Bình thường"};
const assessment={id:1,testDate:"2026-12-20",depressionScore:6,anxietyScore:4,stressScore:10,aiAnalysis:{overview:"Tóm tắt kiểm thử",expertBrief:["Nội dung nhận định kiểm thử"],suggestedQuestions:["Câu hỏi kiểm thử"],riskFlags:[]}};
const appointment={id:11,studentId:1,studentCode:student.studentCode,studentName:student.fullName,classCode:student.classCode,className:student.className,facultyName:student.facultyName,shiftDate:date,startTime:"09:00:00",endTime:"09:30:00",status:"CONFIRMED",serviceType:"TU_VAN_TAM_LY",doctorName:"Chuyên gia kiểm thử",reasonSymptoms:"Nội dung đặt lịch kiểm thử"};
const mood=period=>({period,totalLogs:1,averageMoodLevel:3,logs:[{id:1,logDate:date,moodLevel:3,notes:period==="WEEK"?"Nhật ký 7 ngày":"Nhật ký 30 ngày"}]});
window.__qaCalls=[];
axiosClient.defaults.adapter=async(config)=>{
 window.__qaCalls.push({url:config.url,method:config.method,params:config.params,body:config.data});
 const period=config.params?.period || "MONTH";
 await new Promise(resolve=>setTimeout(resolve,config.url.endsWith("/mood-logs")&&period==="WEEK"?1100:50));
 let data;
 if(config.url==="/notifications") data={items:[],unreadCount:0};
 else if(config.url==="/auth/login") data={...user,token:"qa-token"};
 else if(config.url==="/health-profile") data=config.method==="put"?{...JSON.parse(config.data),updatedAt:"2026-12-21T10:00:00"}:health;
 else if(config.url==="/health-profile/personal-info") data=student;
 else if(config.url==="/health-insurances") data=[{id:1,studentId:1,cardNumber:"1234567890",effectiveDate:"2026-01-01",expirationDate:"2027-12-31",initialHospital:"Cơ sở y tế kiểm thử"}];
 else if(config.url==="/appointments/my-appointments") data=[appointment];
 else if(config.url==="/mental-health/dass21/history") data={scoreTrend:[assessment],latestResult:assessment};
 else if(config.url==="/doctor/appointments") data=[appointment];
 else if(config.url==="/health-profile/personal-info/1") data=student;
 else if(config.url==="/health-profile/1") data=health;
 else if(config.url==="/doctor/students/1/medical-overview") data={studentInfo:student,healthProfile:health,healthInsurance:null,previousCheckups:[]};
 else if(config.url==="/doctor/students/1/mental-health-history") data={latestDass21:assessment,dass21ScoreTrend:[assessment],dass21History:[assessment],moodHistory:mood("MONTH")};
 else if(config.url==="/doctor/students/1/mood-logs") {
  if(scenario==="mood-error"&&period==="WEEK") throw new Error("Lỗi nhật ký kiểm thử");
  data=mood(period);
 }
 else if(config.url==="/admin/users") data=config.method==="post"?{id:4,...JSON.parse(config.data)}:[{id:9001,...user,status:"ACTIVE"}];
 else if(config.url==="/catalogs/classes"||config.url==="/classes") data=[{id:1,classCode:"SE.QA",className:"SE.QA",facultyId:1}];
 else if(config.url==="/catalogs/faculties"||config.url==="/faculties") data=[{id:1,facultyCode:"QA",facultyName:"Khoa kiểm thử"}];
 else if(config.url.startsWith("/medical-records")) data=[];
 else throw new Error(`Unexpected QA request: ${config.method} ${config.url}`);
 return {data:{success:true,data},status:200,statusText:"OK",headers:{},config};
};
history.replaceState(null,"",params.get("route") || "/dashboard");
createRoot(document.getElementById("root")).render(<App />);
