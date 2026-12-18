async function parseResponse(res) {
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    throw new Error(data.error || `Request failed (${res.status})`);
  }
  return data;
}

export async function fetchHealth() {
  return parseResponse(await fetch("/api/health"));
}

export async function fetchDoctors() {
  return parseResponse(await fetch("/api/doctors"));
}

export async function fetchAppointments({ status = "", patient = "", specialty = "" } = {}) {
  const params = new URLSearchParams();
  if (status) params.set("status", status);
  if (specialty) params.set("specialty", specialty);
  if (patient) params.set("patient", patient);
  const query = params.toString();
  return parseResponse(await fetch(`/api/appointments${query ? `?${query}` : ""}`));
}

export async function createAppointment(payload) {
  return parseResponse(
    await fetch("/api/appointments", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(payload),
    })
  );
}

export async function checkInAppointment(id, arrivalTime) {
  return parseResponse(
    await fetch(`/api/appointments/${id}/check-in`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ arrivalTime }),
    })
  );
}

export async function rescheduleAppointment(id, payload) {
  return parseResponse(
    await fetch(`/api/appointments/${id}/reschedule`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(payload),
    })
  );
}

export async function fetchRescheduleHistory(id) {
  return parseResponse(await fetch(`/api/appointments/${id}/reschedule-history`));
}

export async function completeAppointment(id, payload) {
  return parseResponse(
    await fetch(`/api/appointments/${id}/complete`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(payload),
    })
  );
}

export async function fetchRevenueReport(from, to) {
  const params = new URLSearchParams();
  if (from) params.set("from", from);
  if (to) params.set("to", to);
  const query = params.toString();
  return parseResponse(await fetch(`/api/reports/revenue${query ? `?${query}` : ""}`));
}
