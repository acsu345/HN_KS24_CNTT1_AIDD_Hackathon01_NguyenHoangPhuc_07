import { useEffect, useState } from "react";
import {
  checkInAppointment,
  completeAppointment,
  createAppointment,
  fetchAppointments,
  fetchDoctors,
  fetchHealth,
  fetchRescheduleHistory,
  fetchRevenueReport,
  rescheduleAppointment,
} from "./api/appointmentsApi";

const SLOT_TIMES = [
  "08:00", "08:30", "09:00", "09:30", "10:00", "10:30", "11:00", "11:30",
  "13:30", "14:00", "14:30", "15:00", "15:30", "16:00", "16:30",
];

const INITIAL_FORM = {
  doctorId: "1",
  patientName: "",
  appointmentDate: "2026-12-28",
  startTime: "08:00",
};

const STATUS_LABELS = {
  BOOKED: "Đã đặt",
  CHECKED_IN: "Đã đến",
  COMPLETED: "Khám xong",
  CANCELLED: "Đã huỷ",
};

const SPECIALTY_LABELS = {
  GENERAL: "Đa khoa (GENERAL)",
  PEDIATRICS: "Nhi khoa (PEDIATRICS)",
  DERMATOLOGY: "Da liễu (DERMATOLOGY)",
};

const HISTORY_STORAGE_KEY = "clinicq_history_appointment_id";

const money = (value) => `${Number(value || 0).toLocaleString("vi-VN")} VND`;

export default function App() {
  const [today, setToday] = useState("...");
  const [doctors, setDoctors] = useState([]);
  const [appointments, setAppointments] = useState([]);
  const [form, setForm] = useState(INITIAL_FORM);
  const [filters, setFilters] = useState({ status: "", specialty: "", patient: "" });
  const [banner, setBanner] = useState(null);
  const [checkInTarget, setCheckInTarget] = useState(null);
  const [arrivalTime, setArrivalTime] = useState("");
  const [rescheduleTarget, setRescheduleTarget] = useState(null);
  const [rescheduleForm, setRescheduleForm] = useState({ newDate: "", newStartTime: "08:00" });
  const [completeTarget, setCompleteTarget] = useState(null);
  const [completeForm, setCompleteForm] = useState({ serviceFee: "0", discountCode: "" });
  const [historyTargetId, setHistoryTargetId] = useState(
    () => window.localStorage.getItem(HISTORY_STORAGE_KEY) || ""
  );
  const [historyItems, setHistoryItems] = useState([]);
  const [reportRange, setReportRange] = useState({ from: "2026-12-01", to: "2026-12-31" });
  const [report, setReport] = useState(null);

  async function refreshList(nextFilters = filters) {
    try {
      const [healthData, listData] = await Promise.all([fetchHealth(), fetchAppointments(nextFilters)]);
      setToday(healthData.today);
      setAppointments(listData.appointments);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function loadHistory(appointmentId) {
    try {
      const data = await fetchRescheduleHistory(appointmentId);
      const idStr = String(appointmentId);
      setHistoryTargetId(idStr);
      setHistoryItems(data.history || []);
      window.localStorage.setItem(HISTORY_STORAGE_KEY, idStr);
    } catch (err) {
      window.localStorage.removeItem(HISTORY_STORAGE_KEY);
      setHistoryTargetId("");
      setHistoryItems([]);
      setBanner({ type: "err", text: err.message });
    }
  }

  async function loadReport(range = reportRange) {
    try {
      const data = await fetchRevenueReport(range.from, range.to);
      setReport(data);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  useEffect(() => {
    refreshList();
    loadReport();
    fetchDoctors()
      .then((data) => setDoctors(data.doctors))
      .catch((err) => setBanner({ type: "err", text: err.message }));
    const savedHistoryId = window.localStorage.getItem(HISTORY_STORAGE_KEY);
    if (savedHistoryId) {
      loadHistory(savedHistoryId);
    }
  }, []);

  async function handleCreate(event) {
    event.preventDefault();
    try {
      const data = await createAppointment({ ...form, doctorId: Number(form.doctorId) });
      setBanner({ type: "ok", text: `Đã đặt lịch #${data.appointment.id}` });
      setForm(INITIAL_FORM);
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function changeFilter(field, value) {
    const next = { ...filters, [field]: value };
    setFilters(next);
    refreshList(next);
  }

  function openCheckIn(appointment) {
    setRescheduleTarget(null);
    setCompleteTarget(null);
    setCheckInTarget(appointment);
    setArrivalTime(appointment.startTime || "");
  }

  async function handleCheckInSubmit(event) {
    event.preventDefault();
    if (!checkInTarget) return;
    try {
      const data = await checkInAppointment(checkInTarget.id, arrivalTime);
      setBanner({
        type: "ok",
        text: `Đã check-in lịch #${data.appointment.id} lúc ${data.appointment.arrivalTime}`,
      });
      setCheckInTarget(null);
      setArrivalTime("");
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function openReschedule(appointment) {
    setCheckInTarget(null);
    setCompleteTarget(null);
    setRescheduleTarget(appointment);
    setRescheduleForm({
      newDate: appointment.appointmentDate || "",
      newStartTime: appointment.startTime || "08:00",
    });
  }

  async function handleRescheduleSubmit(event) {
    event.preventDefault();
    if (!rescheduleTarget) return;
    try {
      const data = await rescheduleAppointment(rescheduleTarget.id, rescheduleForm);
      const idStr = String(data.appointment.id);
      setBanner({
        type: "ok",
        text: `Đã đổi lịch #${data.appointment.id} sang ${data.appointment.appointmentDate} ${data.appointment.startTime} (phí đổi: ${money(data.fee)})`,
      });
      setRescheduleTarget(null);
      setHistoryTargetId(idStr);
      setHistoryItems(data.history || []);
      window.localStorage.setItem(HISTORY_STORAGE_KEY, idStr);
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function openComplete(appointment) {
    setCheckInTarget(null);
    setRescheduleTarget(null);
    setCompleteTarget(appointment);
    setCompleteForm({ serviceFee: "0", discountCode: "" });
  }

  async function handleCompleteSubmit(event) {
    event.preventDefault();
    if (!completeTarget) return;
    const rawFee = completeForm.serviceFee;
    let parsedServiceFee = 0;
    if (rawFee !== "") {
      parsedServiceFee = /^-?\d+$/.test(rawFee) ? Number(rawFee) : rawFee;
    }
    const payload = {
      serviceFee: parsedServiceFee,
      discountCode: completeForm.discountCode === "" ? null : completeForm.discountCode,
    };
    try {
      const data = await completeAppointment(completeTarget.id, payload);
      const done = data.appointment;
      setBanner({
        type: "ok",
        text: `Đã hoàn tất lịch #${done.id} · Giảm giá: ${money(done.discountAmount)} · Tổng thu: ${money(done.totalAmount)}`,
      });
      setCompleteTarget(null);
      await Promise.all([refreshList(), loadReport()]);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function handleReportSubmit(event) {
    event.preventDefault();
    loadReport(reportRange);
  }

  function closeHistory() {
    setHistoryTargetId("");
    setHistoryItems([]);
    window.localStorage.removeItem(HISTORY_STORAGE_KEY);
  }

  return (
    <div>
      <h1>ClinicQ</h1>
      <div className="meta">Quản lý lịch khám phòng khám · Ngày hệ thống: {today}</div>

      {banner && <div className={`banner ${banner.type}`}>{banner.text}</div>}

      <div className="card">
        <h3>Đặt lịch khám</h3>
        <form className="form-grid" onSubmit={handleCreate}>
          <select value={form.doctorId} onChange={(e) => setForm({ ...form, doctorId: e.target.value })}>
            {doctors.map((doctor) => (
              <option key={doctor.id} value={doctor.id}>
                {doctor.name} - {doctor.specialty} ({money(doctor.consultationFee)})
              </option>
            ))}
          </select>
          <input
            placeholder="Tên bệnh nhân"
            value={form.patientName}
            onChange={(e) => setForm({ ...form, patientName: e.target.value })}
          />
          <span />
          <label>
            Ngày hẹn{" "}
            <input type="date" value={form.appointmentDate} onChange={(e) => setForm({ ...form, appointmentDate: e.target.value })} />
          </label>
          <label>
            Giờ{" "}
            <select value={form.startTime} onChange={(e) => setForm({ ...form, startTime: e.target.value })}>
              {SLOT_TIMES.map((time) => (
                <option key={time} value={time}>{time}</option>
              ))}
            </select>
          </label>
          <button type="submit">Đặt lịch</button>
        </form>
      </div>

      {checkInTarget && (
        <div className="card">
          <h3>
            Check-in lịch #{checkInTarget.id} · {checkInTarget.patientName} ({checkInTarget.appointmentDate}{" "}
            {checkInTarget.startTime})
          </h3>
          <form className="action-row" onSubmit={handleCheckInSubmit}>
            <label>
              Giờ đến (HH:mm){" "}
              <input
                type="text"
                placeholder="HH:mm"
                value={arrivalTime}
                onChange={(e) => setArrivalTime(e.target.value)}
              />
            </label>
            <button type="submit">Xác nhận Check-in</button>
            <button type="button" className="secondary" onClick={() => setCheckInTarget(null)}>
              Huỷ
            </button>
          </form>
        </div>
      )}

      {rescheduleTarget && (
        <div className="card">
          <h3>
            Đổi lịch #{rescheduleTarget.id} · {rescheduleTarget.patientName} (Hiện tại:{" "}
            {rescheduleTarget.appointmentDate} {rescheduleTarget.startTime}, đã đổi{" "}
            {rescheduleTarget.rescheduleCount}/2)
          </h3>
          <form className="action-row" onSubmit={handleRescheduleSubmit}>
            <label>
              Ngày mới{" "}
              <input
                type="date"
                value={rescheduleForm.newDate}
                onChange={(e) => setRescheduleForm({ ...rescheduleForm, newDate: e.target.value })}
              />
            </label>
            <label>
              Giờ mới{" "}
              <select
                value={rescheduleForm.newStartTime}
                onChange={(e) => setRescheduleForm({ ...rescheduleForm, newStartTime: e.target.value })}
              >
                {SLOT_TIMES.map((time) => (
                  <option key={time} value={time}>{time}</option>
                ))}
              </select>
            </label>
            <button type="submit">Xác nhận Đổi lịch</button>
            <button type="button" className="secondary" onClick={() => setRescheduleTarget(null)}>
              Huỷ
            </button>
          </form>
        </div>
      )}

      {completeTarget && (
        <div className="card">
          <h3>
            Hoàn tất khám · Lịch #{completeTarget.id} · {completeTarget.patientName} (Phí khám:{" "}
            {money(completeTarget.consultationFee)}, Phí đổi lịch: {money(completeTarget.rescheduleFee)})
          </h3>
          <form className="action-row" onSubmit={handleCompleteSubmit}>
            <label>
              Phí dịch vụ (VND){" "}
              <input
                type="text"
                placeholder="0"
                value={completeForm.serviceFee}
                onChange={(e) => setCompleteForm({ ...completeForm, serviceFee: e.target.value })}
              />
            </label>
            <label>
              Mã giảm giá{" "}
              <input
                type="text"
                placeholder="HEALTH10"
                value={completeForm.discountCode}
                onChange={(e) => setCompleteForm({ ...completeForm, discountCode: e.target.value })}
              />
            </label>
            <button type="submit">Xác nhận Hoàn tất</button>
            <button type="button" className="secondary" onClick={() => setCompleteTarget(null)}>
              Huỷ
            </button>
          </form>
        </div>
      )}

      {historyTargetId && (
        <div className="card">
          <div className="action-row" style={{ justifyContent: "space-between", marginBottom: "8px" }}>
            <h3 style={{ margin: 0 }}>Lịch sử đổi lịch · Lịch #{historyTargetId}</h3>
            <button type="button" className="secondary" onClick={closeHistory}>
              Đóng
            </button>
          </div>
          {historyItems.length === 0 ? (
            <div className="meta" style={{ marginBottom: 0 }}>Chưa có lịch sử đổi lịch.</div>
          ) : (
            <table>
              <thead>
                <tr>
                  <th>Lần</th>
                  <th>Ngày cũ</th>
                  <th>Giờ cũ</th>
                  <th>Ngày mới</th>
                  <th>Giờ mới</th>
                  <th>Phí đổi</th>
                  <th>Ngày thực hiện</th>
                </tr>
              </thead>
              <tbody>
                {historyItems.map((item, index) => (
                  <tr key={item.id}>
                    <td>{index + 1}</td>
                    <td>{item.oldDate}</td>
                    <td>{item.oldStartTime}</td>
                    <td>{item.newDate}</td>
                    <td>{item.newStartTime}</td>
                    <td>{money(item.rescheduleFee)}</td>
                    <td>{item.executedDate}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}

      <div className="card">
        <div className="filter-row">
          <select value={filters.status} onChange={(e) => changeFilter("status", e.target.value)}>
            <option value="">Tất cả trạng thái</option>
            {Object.entries(STATUS_LABELS).map(([value, label]) => (
              <option key={value} value={value}>{label}</option>
            ))}
          </select>
          <select value={filters.specialty} onChange={(e) => changeFilter("specialty", e.target.value)}>
            <option value="">Tất cả chuyên khoa</option>
            {Object.entries(SPECIALTY_LABELS).map(([value, label]) => (
              <option key={value} value={value}>{label}</option>
            ))}
          </select>
          <input
            placeholder="Tìm tên bệnh nhân"
            value={filters.patient}
            onChange={(e) => changeFilter("patient", e.target.value)}
          />
        </div>
        <table>
          <thead>
            <tr>
              <th>ID</th>
              <th>Bác sĩ</th>
              <th>Chuyên khoa</th>
              <th>Bệnh nhân</th>
              <th>Ngày hẹn</th>
              <th>Giờ</th>
              <th>Giờ đến</th>
              <th>Phí khám</th>
              <th>Đổi lịch</th>
              <th>Tổng tiền</th>
              <th>Trạng thái</th>
              <th>Thao tác</th>
            </tr>
          </thead>
          <tbody>
            {appointments.map((appointment) => (
              <tr key={appointment.id}>
                <td>{appointment.id}</td>
                <td>{appointment.doctor?.name}</td>
                <td>{appointment.doctor?.specialty}</td>
                <td>{appointment.patientName}</td>
                <td>{appointment.appointmentDate}</td>
                <td>{appointment.startTime}</td>
                <td>{appointment.arrivalTime || "-"}</td>
                <td>{money(appointment.consultationFee)}</td>
                <td>
                  {appointment.rescheduleCount > 0
                    ? `${appointment.rescheduleCount}/2 (${money(appointment.rescheduleFee)})`
                    : "0/2"}
                </td>
                <td>{appointment.status === "COMPLETED" ? money(appointment.totalAmount) : "-"}</td>
                <td>{STATUS_LABELS[appointment.status] || appointment.status}</td>
                <td>
                  <div className="action-row">
                    {appointment.status === "BOOKED" && (
                      <>
                        <button type="button" onClick={() => openCheckIn(appointment)}>
                          Check-in
                        </button>
                        <button type="button" className="secondary" onClick={() => openReschedule(appointment)}>
                          Đổi lịch
                        </button>
                      </>
                    )}
                    {appointment.status === "CHECKED_IN" && (
                      <button type="button" onClick={() => openComplete(appointment)}>
                        Hoàn tất
                      </button>
                    )}
                    <button type="button" className="secondary" onClick={() => loadHistory(appointment.id)}>
                      Lịch sử
                    </button>
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <div className="card">
        <h3>Báo cáo theo bác sĩ</h3>
        <form className="action-row" style={{ marginBottom: "12px" }} onSubmit={handleReportSubmit}>
          <label>
            Từ ngày{" "}
            <input
              type="date"
              value={reportRange.from}
              onChange={(e) => setReportRange({ ...reportRange, from: e.target.value })}
            />
          </label>
          <label>
            Đến ngày{" "}
            <input
              type="date"
              value={reportRange.to}
              onChange={(e) => setReportRange({ ...reportRange, to: e.target.value })}
            />
          </label>
          <button type="submit">Xem báo cáo</button>
        </form>
        {report && (
          <table>
            <thead>
              <tr>
                <th>ID</th>
                <th>Bác sĩ</th>
                <th>Chuyên khoa</th>
                <th>Khám xong (COMPLETED)</th>
                <th>Đã huỷ (CANCELLED)</th>
                <th>Doanh thu</th>
              </tr>
            </thead>
            <tbody>
              {report.doctors.map((row) => (
                <tr key={row.doctorId}>
                  <td>{row.doctorId}</td>
                  <td>{row.doctorName}</td>
                  <td>{row.specialty}</td>
                  <td>{row.completedCount}</td>
                  <td>{row.cancelledCount}</td>
                  <td>{money(row.totalRevenue)}</td>
                </tr>
              ))}
              <tr>
                <th colSpan="3">Tổng cộng ({report.from} → {report.to})</th>
                <th>{report.completedCount}</th>
                <th>{report.cancelledCount}</th>
                <th>{money(report.totalRevenue)}</th>
              </tr>
            </tbody>
          </table>
        )}
      </div>
    </div>
  );
}
