import { useCallback, useState } from "react";
import { useSearchParams } from "react-router-dom";
import DassHistoryChart from "../../components/checkup/DassHistoryChart";
import { mentalHealthApi } from "../../api/mentalHealthApi";
import { useAppointmentQuery } from "../../hooks/useAppointmentQuery";
import Modal from "../../components/Modal";
import DassResult from "./DassResult";
import LoadError from "./LoadError";
import DassAssessment from "./DassAssessment";
import MoodJournal from "./MoodJournal";
import "./StudentMentalHealthPage.css";

const sections = [
  ["assessment", "Đánh giá DASS-21"],
  ["journal", "Nhật ký tâm trạng"],
  ["history", "Lịch sử & Biểu đồ xu hướng"],
];

const assessmentTime = new Intl.DateTimeFormat("vi-VN", {
  hour: "2-digit", minute: "2-digit", hourCycle: "h23", timeZone: "Asia/Ho_Chi_Minh",
});
const assessmentDate = new Intl.DateTimeFormat("vi-VN", {
  day: "2-digit", month: "2-digit", year: "numeric", timeZone: "Asia/Ho_Chi_Minh",
});

function HistoryDetails({ record, onClose }) {
  const request = useCallback((signal) => mentalHealthApi.result(record.id, signal), [record.id]);
  const { data, loading, error, reload } = useAppointmentQuery(request);
  const timestamp = data.testDate || record.testDate;
  const time = timestamp ? new Date(timestamp) : null;
  const description = time && Number.isFinite(time.getTime()) ? <time dateTime={timestamp}>
    Thực hiện lúc {assessmentTime.format(time)} · {assessmentDate.format(time)}
  </time> : undefined;

  return <Modal isOpen title="Chi tiết lần đánh giá" description={description} onClose={onClose} className="mental-history-dialog">
    {loading ? <p role="status">Đang tải kết quả…</p>
      : error ? <LoadError error={error} reload={reload} />
      : <DassResult key={record.id} result={data} embedded />}
  </Modal>;
}

function AssessmentHistory() {
  const { data, loading, error, reload } = useAppointmentQuery(mentalHealthApi.dassHistory);
  const [selected, setSelected] = useState(null);
  return <>
    <DassHistoryChart scoreTrend={data.scoreTrend} latestResult={data.latestResult}
      loading={loading} error={error} onRetry={reload} />
    {data.results?.length > 0 && <section className="mental-panel mental-result-history">
      <h2>Các lần đánh giá</h2>
      <ul className="mental-logs">
        {data.results.map((record) => <li key={record.id}>
          <time dateTime={record.testDate}>{new Date(record.testDate).toLocaleString("vi-VN", { timeZone: "Asia/Ho_Chi_Minh" })}</time>
          <button className="button secondary" type="button" onClick={() => setSelected(record)}>Xem kết quả</button>
        </li>)}
      </ul>
    </section>}
    {selected != null && <HistoryDetails record={selected} onClose={() => setSelected(null)} />}
  </>;
}

export default function StudentMentalHealthPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const tabParam = searchParams.get("tab");
  const section = sections.some(([id]) => id === tabParam) ? tabParam : "assessment";
  const [visitedJournal, setVisitedJournal] = useState(section === "journal");
  const mountJournal = visitedJournal || section === "journal";

  return <div className="student-mental">
    <header className="mental-heading">
      <h1>Sức khỏe tinh thần</h1>
      <p>Theo dõi cảm xúc, đánh giá mức độ căng thẳng và kết nối với chuyên gia tâm lý học đường.</p>
    </header>
    <nav className="mental-nav" aria-label="Sức khỏe tinh thần">
      {sections.map(([id, label]) => <button key={id} type="button"
        aria-current={section === id ? "page" : undefined}
        onClick={() => {
          if (id === "journal") setVisitedJournal(true);
          setSearchParams({ tab: id }, { replace: true });
        }}>{label}</button>)}
    </nav>
    <div hidden={section !== "assessment"}><DassAssessment /></div>
    {section === "history" && <AssessmentHistory />}
    {mountJournal && <div hidden={section !== "journal"}><MoodJournal /></div>}
  </div>;
}
