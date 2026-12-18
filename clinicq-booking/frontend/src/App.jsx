import { useEffect, useState } from "react";
import { createAppointment, fetchAppointments, fetchDoctors, fetchHealth } from "./api/appointmentsApi";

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

const money = (value) => `${Number(value || 0).toLocaleString("vi-VN")} VND`;

export default function App() {
  const [today, setToday] = useState("...");
  const [doctors, setDoctors] = useState([]);
  const [appointments, setAppointments] = useState([]);
  const [form, setForm] = useState(INITIAL_FORM);
  const [filters, setFilters] = useState({ status: "", patient: "" });
  const [banner, setBanner] = useState(null);

  async function refreshList(nextFilters = filters) {
    try {
      const [healthData, listData] = await Promise.all([fetchHealth(), fetchAppointments(nextFilters)]);
      setToday(healthData.today);
      setAppointments(listData.appointments);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  useEffect(() => {
    refreshList();
    fetchDoctors()
      .then((data) => setDoctors(data.doctors))
      .catch((err) => setBanner({ type: "err", text: err.message }));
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

      <div className="card">
        <div className="filter-row">
          <select value={filters.status} onChange={(e) => changeFilter("status", e.target.value)}>
            <option value="">Tất cả trạng thái</option>
            {Object.entries(STATUS_LABELS).map(([value, label]) => (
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
              <th>ID</th><th>Bác sĩ</th><th>Bệnh nhân</th><th>Ngày hẹn</th><th>Giờ</th><th>Phí khám</th><th>Trạng thái</th>
            </tr>
          </thead>
          <tbody>
            {appointments.map((appointment) => (
              <tr key={appointment.id}>
                <td>{appointment.id}</td>
                <td>{appointment.doctor?.name}</td>
                <td>{appointment.patientName}</td>
                <td>{appointment.appointmentDate}</td>
                <td>{appointment.startTime}</td>
                <td>{money(appointment.consultationFee)}</td>
                <td>{STATUS_LABELS[appointment.status] || appointment.status}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}
