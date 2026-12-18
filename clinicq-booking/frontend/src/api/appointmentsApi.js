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

export async function fetchAppointments({ status = "", patient = "" } = {}) {
  const params = new URLSearchParams();
  if (status) params.set("status", status);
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
