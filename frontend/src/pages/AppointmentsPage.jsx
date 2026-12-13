import { useState } from "react";
import { Link } from "react-router-dom";
import { useAuth } from "../context/AuthContext";
import { useApi } from "../hooks/useApi";
import { LoadingSpinner, ErrorMessage } from "../components/Common";
import { Pagination } from "../components/Filters";
import AppointmentCard from "../components/AppointmentCard";
import "../assets/appointments.css";

const tabs = [
  { value: "UPCOMING", label: "À venir", empty: "Vous n’avez aucun rendez-vous à venir." },
  { value: "PAST", label: "Historique", empty: "Vous n’avez aucun rendez-vous passé." },
];
const size = 6;

export default function AppointmentsPage() {
  const { user } = useAuth();
  const [scope, setScope] = useState("UPCOMING");
  const [page, setPage] = useState(0);
  const { data, error } = useApi(
    "/appointments?scope=" + scope + "&page=" + page + "&size=" + size,
    150,
  );
  const tab = tabs.find((t) => t.value === scope);
  return (
    <>
      <h1>Mon espace</h1>
      <section className="panel flex flex-wrap items-center justify-between gap-4 mb-7">
        <div>
          <h2>
            {user?.firstName} {user?.lastName}
          </h2>
          <p>{user?.email}</p>
        </div>
        <Link className="btn" to="/doctors">
          Prendre rendez-vous
        </Link>
      </section>
      <nav className="tabs" aria-label="Filtrer les rendez-vous">
        {tabs.map((t) => (
          <button
            key={t.value}
            aria-pressed={t.value === scope}
            onClick={() => {
              setScope(t.value);
              setPage(0);
            }}
          >
            {t.label}
          </button>
        ))}
      </nav>
      <ErrorMessage message={error} />
      {!error &&
        (!data ? (
          <LoadingSpinner />
        ) : !data.content.length ? (
          <section className="panel">
            <p>{tab.empty}</p>
            <Link className="btn light mt-4" to="/doctors">
              Consulter l’annuaire des médecins
            </Link>
          </section>
        ) : (
          <>
            <p className="mb-4">
              {data.totalElements} rendez-vous {tab.value === "UPCOMING" ? "à venir" : "passé"}
              {data.totalElements > 1 ? "s" : ""}
            </p>
            <div className="grid gap-5">
              {data.content.map((a) => (
                <AppointmentCard key={a.id} appointment={a} />
              ))}
            </div>
            <Pagination pages={data.totalPages} page={page} onChange={setPage} />
          </>
        ))}
    </>
  );
}
