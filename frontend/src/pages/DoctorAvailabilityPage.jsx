import { useState } from "react";
import { Link } from "react-router-dom";
import { Trash2 } from "lucide-react";
import { useAuth } from "../context/AuthContext";
import { useApi } from "../hooks/useApi";
import { api, problem } from "../services/api";
import { LoadingSpinner, ErrorMessage } from "../components/Common";

const days = [
  "Lundi",
  "Mardi",
  "Mercredi",
  "Jeudi",
  "Vendredi",
  "Samedi",
  "Dimanche",
];
const durations = [15, 20, 30, 45, 60];
const zone = "Africa/Casablanca";
const moment = new Intl.DateTimeFormat("fr-FR", {
  dateStyle: "full",
  timeStyle: "short",
  timeZone: zone,
});
const today = () => new Date().toISOString().slice(0, 10);

const blankSlot = {
  dayOfWeek: "1",
  startTime: "09:00",
  endTime: "17:00",
  slotDurationMinutes: "30",
  validFrom: today(),
  validUntil: "",
};
const blankPeriod = { start: "", end: "", reason: "" };

export default function DoctorAvailabilityPage() {
  const { user } = useAuth();
  const [version, setVersion] = useState(0);
  const [slot, setSlot] = useState(blankSlot);
  const [period, setPeriod] = useState(blankPeriod);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const { data, error: loadError } = useApi("/doctor/availability?v=" + version);
  const isDoctor = (user?.roles || []).includes("DOCTOR");

  async function run(action, message) {
    setBusy(true);
    setError("");
    setNotice("");
    try {
      await action();
      setNotice(message);
      setVersion((v) => v + 1);
      return true;
    } catch (e) {
      setError(problem(e));
      return false;
    } finally {
      setBusy(false);
    }
  }

  function addSlot(e) {
    e.preventDefault();
    run(
      () =>
        api.post("/doctor/availabilities", {
          dayOfWeek: Number(slot.dayOfWeek),
          startTime: slot.startTime,
          endTime: slot.endTime,
          slotDurationMinutes: Number(slot.slotDurationMinutes),
          validFrom: slot.validFrom || null,
          validUntil: slot.validUntil || null,
        }),
      "Créneau ajouté.",
    ).then((ok) => {
      if (ok) setSlot({ ...blankSlot, validFrom: today() });
    });
  }

  function addPeriod(e) {
    e.preventDefault();
    run(
      () =>
        api.post("/doctor/blocked-periods", {
          start: period.start,
          end: period.end,
          reason: period.reason,
        }),
      "Indisponibilité enregistrée.",
    ).then((ok) => {
      if (ok) setPeriod(blankPeriod);
    });
  }

  const remove = (url, message) => run(() => api.delete(url), message);

  if (!isDoctor)
    return (
      <>
        <h1>Mes disponibilités</h1>
        <section className="panel">
          <p>
            Cette page est réservée aux médecins. Le compte {user?.email} n’a pas
            ce rôle.
          </p>
          <Link className="btn light mt-4" to="/doctors">
            Consulter l’annuaire des médecins
          </Link>
        </section>
      </>
    );

  return (
    <>
      <h1>Mes disponibilités</h1>
      <section className="panel flex flex-wrap items-center justify-between gap-4 mb-7">
        <div>
          <h2>
            Dr {user?.firstName} {user?.lastName}
          </h2>
          <p>{user?.email}</p>
        </div>
        <Link className="btn light" to="/doctors">
          Voir l’annuaire
        </Link>
      </section>

      <ErrorMessage message={error || loadError} />
      {notice && (
        <p role="status" className="text-teal-700 mb-4">
          {notice}
        </p>
      )}

      {!data ? (
        <LoadingSpinner />
      ) : (
        <>
          <section className="panel mb-7">
            <h2>Créneaux hebdomadaires</h2>
            <p>
              Un créneau revient chaque semaine à sa date et son heure, à partir
              de sa date de début. Les rendez-vous se découpent selon la durée
              choisie.
            </p>
            <form
              onSubmit={addSlot}
              className="grid md:grid-cols-3 gap-4 mt-5 mb-6"
            >
              <label>
                Jour
                <select
                  value={slot.dayOfWeek}
                  onChange={(e) => setSlot({ ...slot, dayOfWeek: e.target.value })}
                >
                  {days.map((d, i) => (
                    <option key={d} value={i + 1}>
                      {d}
                    </option>
                  ))}
                </select>
              </label>
              <label>
                Heure de début
                <input
                  type="time"
                  required
                  value={slot.startTime}
                  onChange={(e) => setSlot({ ...slot, startTime: e.target.value })}
                />
              </label>
              <label>
                Heure de fin
                <input
                  type="time"
                  required
                  value={slot.endTime}
                  onChange={(e) => setSlot({ ...slot, endTime: e.target.value })}
                />
              </label>
              <label>
                Durée d’un rendez-vous
                <select
                  value={slot.slotDurationMinutes}
                  onChange={(e) =>
                    setSlot({ ...slot, slotDurationMinutes: e.target.value })
                  }
                >
                  {durations.map((d) => (
                    <option key={d} value={d}>
                      {d} minutes
                    </option>
                  ))}
                </select>
              </label>
              <label>
                À partir du
                <input
                  type="date"
                  required
                  value={slot.validFrom}
                  onChange={(e) => setSlot({ ...slot, validFrom: e.target.value })}
                />
              </label>
              <label>
                Jusqu’au (facultatif)
                <input
                  type="date"
                  value={slot.validUntil}
                  onChange={(e) => setSlot({ ...slot, validUntil: e.target.value })}
                />
              </label>
              <button className="btn md:col-span-3" disabled={busy}>
                Ajouter ce créneau
              </button>
            </form>

            {data.availabilities.length === 0 ? (
              <p>Aucun créneau pour l’instant.</p>
            ) : (
              <ul>
                {data.availabilities.map((a) => (
                  <li
                    key={a.id}
                    className="flex flex-wrap items-center justify-between gap-3 py-3 border-t"
                  >
                    <span>
                      <strong>{days[a.dayOfWeek - 1]}</strong> · {a.startTime} –{" "}
                      {a.endTime} · rendez-vous de {a.slotDurationMinutes} min ·
                      du {a.validFrom}
                      {a.validUntil ? " au " + a.validUntil : ""}
                    </span>
                    <button
                      type="button"
                      disabled={busy}
                      className="flex gap-2"
                      onClick={() =>
                        remove(
                          "/doctor/availabilities/" + a.id,
                          "Créneau retiré.",
                        )
                      }
                    >
                      <Trash2 size={18} />
                      Retirer
                    </button>
                  </li>
                ))}
              </ul>
            )}
          </section>

          <section className="panel">
            <h2>Indisponibilités</h2>
            <p>
              Une indisponibilité bloque une période précise : congé, formation,
              urgence. Elle s’affiche du plus récent au plus ancien.
            </p>
            <form
              onSubmit={addPeriod}
              className="grid md:grid-cols-3 gap-4 mt-5 mb-6"
            >
              <label>
                Début
                <input
                  type="datetime-local"
                  required
                  value={period.start}
                  onChange={(e) => setPeriod({ ...period, start: e.target.value })}
                />
              </label>
              <label>
                Fin
                <input
                  type="datetime-local"
                  required
                  value={period.end}
                  onChange={(e) => setPeriod({ ...period, end: e.target.value })}
                />
              </label>
              <label>
                Motif (facultatif)
                <input
                  type="text"
                  maxLength={255}
                  placeholder="Congé, formation…"
                  value={period.reason}
                  onChange={(e) => setPeriod({ ...period, reason: e.target.value })}
                />
              </label>
              <button className="btn md:col-span-3" disabled={busy}>
                Bloquer cette période
              </button>
            </form>

            {data.blockedPeriods.length === 0 ? (
              <p>Aucune indisponibilité enregistrée.</p>
            ) : (
              <ul>
                {data.blockedPeriods.map((b) => (
                  <li
                    key={b.id}
                    className="flex flex-wrap items-center justify-between gap-3 py-3 border-t"
                  >
                    <span>
                      <strong>{moment.format(new Date(b.start))}</strong> ·{" "}
                      {b.reason || "sans motif"}
                    </span>
                    <button
                      type="button"
                      disabled={busy}
                      className="flex gap-2"
                      onClick={() =>
                        remove(
                          "/doctor/blocked-periods/" + b.id,
                          "Indisponibilité retirée.",
                        )
                      }
                    >
                      <Trash2 size={18} />
                      Retirer
                    </button>
                  </li>
                ))}
              </ul>
            )}
          </section>
        </>
      )}
    </>
  );
}
