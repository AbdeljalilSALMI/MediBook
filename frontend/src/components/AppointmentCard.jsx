import { Link } from "react-router-dom";
import { CalendarDays, Clock, MapPin, Banknote, ArrowRight } from "lucide-react";
import { Portrait } from "./Common";

const zone = "Africa/Casablanca";
const day = new Intl.DateTimeFormat("fr-FR", {
  weekday: "long",
  day: "numeric",
  month: "long",
  year: "numeric",
  timeZone: zone,
});
const hour = new Intl.DateTimeFormat("fr-FR", {
  hour: "2-digit",
  minute: "2-digit",
  timeZone: zone,
});
const statuses = {
  PENDING: { label: "En attente", tone: "bg-[#fff4e0] text-[#8a5a00]" },
  CONFIRMED: { label: "Confirmé", tone: "bg-[#e4faf7] text-[#00736d]" },
  CANCELLED: { label: "Annulé", tone: "bg-[#fdeaea] text-[#a12727]" },
  COMPLETED: { label: "Terminé", tone: "bg-[#eef2f7] text-[#48627d]" },
  NO_SHOW: { label: "Non honoré", tone: "bg-[#fdeaea] text-[#a12727]" },
};

export default function AppointmentCard({ appointment: a }) {
  const status = statuses[a.status] || {
    label: a.status,
    tone: "bg-[#eef2f7] text-[#48627d]",
  };
  return (
    <article className="panel">
      <div className="flex flex-wrap items-start gap-5">
        <div className="w-[92px] shrink-0 overflow-hidden rounded-full">
          <Portrait name={"Dr " + a.doctor.name} src={a.doctor.profileImage} />
        </div>
        <div className="grow">
          <div className="flex flex-wrap items-center gap-3 mb-1">
            <h2>Dr {a.doctor.name}</h2>
            <span
              className={
                "rounded-full px-3 py-1 text-sm font-semibold " + status.tone
              }
            >
              {status.label}
            </span>
          </div>
          <strong>{a.doctor.specialty}</strong>
          <ul className="mt-4 space-y-2">
            <li className="flex items-center gap-3">
              <CalendarDays size={19} />
              {capitalize(day.format(new Date(a.start)))}
            </li>
            <li className="flex items-center gap-3">
              <Clock size={19} />
              {hour.format(new Date(a.start))} – {hour.format(new Date(a.end))}
            </li>
            <li className="flex items-center gap-3">
              <MapPin size={19} />
              {a.doctor.city}
            </li>
            <li className="flex items-center gap-3">
              <Banknote size={19} />
              {a.consultationPrice} MAD
            </li>
          </ul>
          {a.status === "CANCELLED" && a.cancellationReason && (
            <p className="mt-4">Motif d’annulation : {a.cancellationReason}</p>
          )}
          <Link className="btn light mt-5" to={"/doctors/" + a.doctor.id}>
            Voir le profil du médecin <ArrowRight size={18} />
          </Link>
        </div>
      </div>
    </article>
  );
}

function capitalize(text) {
  return text.charAt(0).toUpperCase() + text.slice(1);
}
