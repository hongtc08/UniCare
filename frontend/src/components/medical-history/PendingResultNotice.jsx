import { Clock3 } from "lucide-react";
import { pendingResultMessage } from "../../utils/studentResults";
import "./PendingResultNotice.css";

export default function PendingResultNotice() {
  return <span className="student-result-pending"><Clock3 size={16} aria-hidden="true" />{pendingResultMessage}</span>;
}
