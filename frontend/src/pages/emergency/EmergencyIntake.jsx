import { useState } from "react";
import { Plus } from "lucide-react";
import { useNavigate } from "react-router-dom";
import EmergencyIntakeModal from "../../components/emergency/EmergencyIntakeModal";
import "./EmergencyIntake.css";

export default function EmergencyIntake() {
  const [open, setOpen] = useState(false);
  const navigate = useNavigate();

  return (
    <section className="emergency-page" aria-labelledby="emergency-title">
      <header className="emergency-page-heading">
        <div>
          <h1 id="emergency-title">Tiếp nhận cấp cứu</h1>
          <p>Tra cứu sinh viên, xem hồ sơ y tế và mở phiếu khám cấp cứu.</p>
        </div>
        <button type="button" className="emergency-button emergency-button-primary" onClick={() => setOpen(true)}>
          <Plus size={18} aria-hidden="true" /> Tiếp nhận ca khẩn cấp
        </button>
      </header>
      {open && (
        <EmergencyIntakeModal
          onClose={() => setOpen(false)}
          onCreated={(checkup) => navigate(`/doctor/checkups/${checkup.id}`)}
        />
      )}
    </section>
  );
}
