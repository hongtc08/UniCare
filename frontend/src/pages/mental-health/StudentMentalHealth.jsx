import { useState } from "react";
import DassHistoryChart from "../../components/checkup/DassHistoryChart";
import { studentMentalHealthApi } from "../../api/studentMentalHealthApi";
import { useAppointmentQuery } from "../../hooks/useAppointmentQuery";
import DassAssessment from "./DassAssessment";
import MoodJournal from "./MoodJournal";
import "./StudentMentalHealth.css";

const sections = [
  ["assessment", "Đánh giá DASS-21"],
  ["history", "Lịch sử đánh giá"],
  ["journal", "Nhật ký tâm trạng"],
];

function AssessmentHistory() {
  const { data, loading, error, reload } = useAppointmentQuery(studentMentalHealthApi.dassHistory);
  return <DassHistoryChart scoreTrend={data.scoreTrend} latestResult={data.latestResult}
    loading={loading} error={error} onRetry={reload} />;
}

export default function StudentMentalHealth() {
  const [section, setSection] = useState("assessment");
  const [visitedJournal, setVisitedJournal] = useState(false);

  return <div className="student-mental">
    <header className="mental-heading">
      <h1>Sức khỏe tinh thần</h1>
      <p>Theo dõi cảm xúc, đánh giá mức độ căng thẳng và kết nối với chuyên gia tâm lý học đường.</p>
    </header>
    <nav className="mental-nav" aria-label="Sức khỏe tinh thần">
      {sections.map(([id, label]) => <button key={id} type="button"
        aria-current={section === id ? "page" : undefined}
        onClick={() => {
          setSection(id);
          if (id === "journal") setVisitedJournal(true);
        }}>{label}</button>)}
    </nav>
    <div hidden={section !== "assessment"}><DassAssessment /></div>
    {section === "history" && <AssessmentHistory />}
    {visitedJournal && <div hidden={section !== "journal"}><MoodJournal /></div>}
  </div>;
}
