import { useState } from "react";
import { CalendarDays } from "lucide-react";
import { ErrorMessage, LoadingSpinner } from "../components/Common";
import { useApi } from "../hooks/useApi";
import { api, problem } from "../services/api";

const timeZone = "Africa/Casablanca";
const time = new Intl.DateTimeFormat("fr-FR", {
  timeZone, hour: "2-digit", minute: "2-digit",
});
const day = new Intl.DateTimeFormat("fr-FR", {
  timeZone: "UTC", dateStyle: "long",
});
const dateInput = new Intl.DateTimeFormat("fr-CA", {
  timeZone, year: "numeric", month: "2-digit", day: "2-digit",
});
const price = new Intl.NumberFormat("fr-MA", { style: "currency", currency: "MAD" });
const patientName = (p) => `${p.firstName} ${p.lastName}`;
const hours = (slot) => `${time.format(new Date(slot.start))} à ${time.format(new Date(slot.end))}`;

function PatientResults({ query, patient, onPick }) {
  const { data, error } = useApi(`/secretary/patients?q=${encodeURIComponent(query)}`, 250);
  if (error) return <ErrorMessage message={error} />;
  if (!data) return <LoadingSpinner />;
  if (!data.length) return <p>Aucun patient trouvé.</p>;
  return (
    <label>
      Patient
      <select value={patient?.id ?? ""} onChange={(e) => onPick(data.find((p) => String(p.id) === e.target.value))}>
        <option value="">Sélectionner un patient</option>
        {data.map((p) => <option key={p.id} value={p.id}>{patientName(p)} ({p.email})</option>)}
      </select>
    </label>
  );
}

function Slots({ doctorId, date, slot, onPick }) {
  const { data, error } = useApi(`/secretary/doctors/${doctorId}/slots?date=${encodeURIComponent(date)}`);
  if (error) return <ErrorMessage message={error} />;
  if (!data) return <LoadingSpinner />;
  const available = data.days[0]?.slots ?? [];
  if (!available.length) return <p>Aucun créneau libre. Choisissez une autre date.</p>;
  return (
    <div className="grid grid-cols-2 gap-2 sm:grid-cols-3 lg:grid-cols-4" role="group" aria-label="Créneaux libres">
      {available.map((item) => (
        <button
          key={item.start}
          type="button"
          aria-pressed={slot?.start === item.start}
          onClick={() => onPick(item)}
          className="rounded-xl border border-[#dfe8f1] p-2 text-sm aria-pressed:border-[#1459dc] aria-pressed:bg-[#1459dc] aria-pressed:text-white!"
        >
          {hours(item)}
        </button>
      ))}
    </div>
  );
}

export default function SecretaryAppointmentPage() {
  const { data: doctors, error: doctorsError } = useApi("/secretary/doctors");
  const today = dateInput.format(new Date());
  const horizon = new Date(`${today}T00:00:00Z`);
  horizon.setUTCDate(horizon.getUTCDate() + 30);
  const lastDay = horizon.toISOString().slice(0, 10);
  const [doctorId, setDoctorId] = useState("");
  const [date, setDate] = useState(today);
  const [query, setQuery] = useState("");
  const [patient, setPatient] = useState();
  const [slot, setSlot] = useState();
  const [refresh, setRefresh] = useState(0);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");
  const doctor = doctors?.find((d) => String(d.id) === doctorId);
  const validDate = date && date >= today && date <= lastDay;
  const ready = doctor && patient && slot && validDate;

  function clearMessages() {
    setError("");
    setSuccess("");
  }

  async function create(e) {
    e.preventDefault();
    if (!ready || busy) return;
    clearMessages();
    setBusy(true);
    try {
      await api.post("/secretary/appointments", { doctorId: doctor.id, patientId: patient.id, start: slot.start });
      setSuccess(`Rendez-vous créé pour ${patientName(patient)}. Statut : en attente.`);
      setSlot(undefined);
      setRefresh((n) => n + 1);
    } catch (e) {
      setError(problem(e));
      if (e.response?.status === 409) {
        setSlot(undefined);
        setRefresh((n) => n + 1);
      }
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="mx-auto max-w-4xl space-y-5">
      <div>
        <p className="eyebrow">ESPACE SECRÉTARIAT</p>
        <h1 className="mt-2 mb-2">Créer un rendez-vous</h1>
        <p>Choisissez un médecin, un patient et un créneau libre.</p>
      </div>
      <ErrorMessage message={doctorsError} />
      {!doctors && !doctorsError && <LoadingSpinner />}
      {doctors?.length === 0 && <p className="panel">Aucun médecin ne vous est attribué.</p>}
      {doctors?.length > 0 && (
        <form onSubmit={create} className="panel">
          <fieldset disabled={busy} className="space-y-5">
            <div className="grid gap-4 sm:grid-cols-2">
              <label>
                Médecin
                <select value={doctorId} onChange={(e) => { setDoctorId(e.target.value); setSlot(undefined); clearMessages(); }} required>
                  <option value="">Sélectionner un médecin</option>
                  {doctors.map((d) => <option key={d.id} value={d.id}>{d.name} ({d.specialty})</option>)}
                </select>
              </label>
              <label>
                Date
                <input type="date" min={today} max={lastDay} value={date} onChange={(e) => { setDate(e.target.value); setSlot(undefined); clearMessages(); }} required />
              </label>
            </div>
            <label>
              Rechercher un patient
              <input type="search" placeholder="Nom, prénom ou e-mail" maxLength={100} value={query} onChange={(e) => { setQuery(e.target.value); setPatient(undefined); clearMessages(); }} />
            </label>
            {query.trim().length >= 2 ? (
              <PatientResults query={query.trim()} patient={patient} onPick={(p) => { setPatient(p); clearMessages(); }} />
            ) : <p className="text-sm">Saisissez au moins deux caractères.</p>}
            <section className="space-y-3 border-t border-[#dfe8f1] pt-5">
              <h2 className="flex items-center gap-2"><CalendarDays size={22} /> Créneaux libres</h2>
              <p className="text-sm">Horaires du Maroc. Réservation au moins une heure à l’avance.</p>
              {doctor && validDate ? (
                <Slots key={`${doctorId}-${date}-${refresh}`} doctorId={doctorId} date={date} slot={slot} onPick={(s) => { setSlot(s); clearMessages(); }} />
              ) : <p>Sélectionnez un médecin et une date.</p>}
            </section>
            <div className="rounded-xl bg-[#ebf3ff] p-4">
              <strong>Récapitulatif</strong>
              <p aria-live="polite">
                {ready ? `${patientName(patient)} · ${doctor.name} · ${day.format(new Date(`${date}T12:00:00Z`))}, ${hours(slot)} · ${price.format(doctor.consultationPrice)}`
                  : "Sélectionnez le médecin, le patient et l’heure du rendez-vous."}
              </p>
            </div>
            <ErrorMessage message={error} />
            {success && <p role="status" className="text-teal-700">{success}</p>}
            <button className="btn" disabled={!ready || busy}>{busy ? "Création en cours…" : "Créer le rendez-vous"}</button>
          </fieldset>
        </form>
      )}
    </section>
  );
}
