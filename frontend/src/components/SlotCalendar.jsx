import { useState } from "react";
import { CalendarDays } from "lucide-react";
import { useApi } from "../hooks/useApi";
import { LoadingSpinner, ErrorMessage } from "./Common";

const clock = new Intl.DateTimeFormat("fr-FR", {
  timeZone: "Africa/Casablanca",
  hour: "2-digit",
  minute: "2-digit",
});
const weekday = new Intl.DateTimeFormat("fr-FR", {
  weekday: "short",
  timeZone: "UTC",
});
const day = new Intl.DateTimeFormat("fr-FR", {
  day: "numeric",
  month: "short",
  timeZone: "UTC",
});

const noon = (date) => new Date(date + "T12:00:00Z");

export default function SlotCalendar({ doctorId }) {
  const { data, error } = useApi(
    "/doctors/" + encodeURIComponent(doctorId) + "/slots?days=7",
  );
  const [picked, setPicked] = useState(0);
  if (error) return <ErrorMessage message={error} />;
  if (!data) return <LoadingSpinner />;
  const days = data.days || [];
  const index = Math.min(picked, Math.max(days.length - 1, 0));
  const current = days[index];

  return (
    <section className="panel mt-6 space-y-5">
      <h2 className="flex items-center gap-2">
        <CalendarDays />
        Disponibilités
      </h2>
      {days.length === 0 ? (
        <p>Aucune disponibilité publiée pour le moment.</p>
      ) : (
        <>
          <div
            className="flex flex-wrap gap-2"
            role="tablist"
            aria-label="Choisir un jour"
          >
            {days.map((d, i) => (
              <button
                key={d.date}
                type="button"
                role="tab"
                aria-selected={i === index}
                onClick={() => setPicked(i)}
                style={
                  i === index
                    ? { background: "#1459dc", color: "#fff" }
                    : { background: "#ebf3ff", color: "#1459dc" }
                }
                className="rounded-xl px-3 py-2 text-sm font-semibold"
              >
                <span className="block capitalize">
                  {weekday.format(noon(d.date))}
                </span>
                <span className="block font-normal">{day.format(noon(d.date))}</span>
              </button>
            ))}
          </div>
          {current && current.slots.length > 0 ? (
            <ul
              className="flex flex-wrap gap-2"
              aria-label={"Créneaux du " + current.date}
            >
              {current.slots.map((slot) => (
                <li
                  key={slot.start}
                  className="rounded-xl border border-[#dfe8f1] px-3 py-2 font-semibold"
                >
                  {clock.format(new Date(slot.start))}
                </li>
              ))}
            </ul>
          ) : (
            <p>Aucun créneau libre ce jour-là. Essayez un autre jour.</p>
          )}
          <p className="text-sm">
            La réservation en ligne sera disponible dans une prochaine version.
          </p>
        </>
      )}
    </section>
  );
}
