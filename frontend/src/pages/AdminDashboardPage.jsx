import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { useApi } from "../hooks/useApi";
import { api, problem } from "../services/api";
import { LoadingSpinner, ErrorMessage } from "../components/Common";

const TABS = [
  ["requests", "Demandes en attente"],
  ["doctors", "Médecins"],
  ["patients", "Patients"],
];

const date = (value) => new Date(value).toLocaleDateString("fr-MA");

function statusOf(d) {
  if (d.status === "PENDING") return ["En attente", "text-amber-700"];
  if (d.status === "REJECTED") return ["Refusé", "text-red-700"];
  return d.enabled
    ? ["Actif", "text-teal-700"]
    : ["Désactivé", "text-red-700"];
}

function Pages({ page, total, onChange }) {
  if (total <= 1) return null;
  return (
    <div className="flex items-center justify-center gap-5 pt-4 border-t">
      <button type="button" disabled={page === 0} onClick={() => onChange(page - 1)}>
        Précédent
      </button>
      <span>
        Page {page + 1} sur {total}
      </span>
      <button type="button" disabled={page + 1 >= total} onClick={() => onChange(page + 1)}>
        Suivant
      </button>
    </div>
  );
}

function Doctors({ pendingOnly, version, busy, act }) {
  const [page, setPage] = useState(0);
  const { data, error } = useApi(
    `/admin/doctors?page=${page}${pendingOnly ? "&status=PENDING" : ""}&v=${version}`,
  );
  useEffect(() => {
    // La dernière demande d'une page vient d'être traitée : revenir à la page précédente.
    if (page > 0 && data && data.content.length === 0) setPage(page - 1);
  }, [page, data]);
  if (error) return <ErrorMessage message={error} />;
  if (!data) return <LoadingSpinner />;
  if (data.totalElements === 0)
    return <p>{pendingOnly ? "Aucune demande en attente." : "Aucun médecin."}</p>;

  return (
    <>
      <ul>
        {data.content.map((d) => {
          const name = `${d.firstName} ${d.lastName}`;
          const [status, color] = statusOf(d);
          return (
            <li key={d.id} className="flex flex-wrap justify-between gap-4 py-4 border-t first:border-t-0">
              <div className="min-w-0 break-words">
                <p>
                  <strong>Dr {name}</strong> · {d.specialty} ·{" "}
                  <span className={color}>{status}</span>
                </p>
                <p>
                  {d.email} · {d.phone}
                </p>
                <details>
                  <summary className="cursor-pointer">Voir les informations</summary>
                  <p>N° d’inscription à l’Ordre : {d.licenseNumber || "non renseigné"}</p>
                  <p>
                    Cabinet : {d.professionalAddress}, {d.city}
                  </p>
                  <p>
                    Consultation : {d.consultationPrice} MAD · Expérience :{" "}
                    {d.yearsOfExperience} an(s)
                  </p>
                  {d.biography && <p>{d.biography}</p>}
                  <p>Inscription : {date(d.createdAt)}</p>
                </details>
              </div>
              <div className="flex flex-wrap items-start gap-3">
                {d.status !== "APPROVED" && (
                  <button
                    type="button"
                    className="btn"
                    disabled={busy}
                    onClick={() => act(d.id, "approve", `Le compte de Dr ${name} est accepté.`)}
                  >
                    Accepter
                  </button>
                )}
                {d.status === "PENDING" && (
                  <button
                    type="button"
                    className="btn light !w-auto"
                    disabled={busy}
                    onClick={() =>
                      window.confirm(`Refuser la demande de Dr ${name} ?`) &&
                      act(d.id, "reject", `La demande de Dr ${name} est refusée.`)
                    }
                  >
                    Refuser
                  </button>
                )}
                {d.status === "APPROVED" && (
                  <button
                    type="button"
                    className="btn light !w-auto"
                    disabled={busy}
                    onClick={() =>
                      d.enabled
                        ? window.confirm(`Désactiver le compte de Dr ${name} ?`) &&
                          act(d.id, "disable", `Le compte de Dr ${name} est désactivé.`)
                        : act(d.id, "enable", `Le compte de Dr ${name} est réactivé.`)
                    }
                  >
                    {d.enabled ? "Désactiver" : "Réactiver"}
                  </button>
                )}
              </div>
            </li>
          );
        })}
      </ul>
      <Pages page={page} total={data.totalPages} onChange={setPage} />
    </>
  );
}

function Patients() {
  const [q, setQ] = useState("");
  const [page, setPage] = useState(0);
  const { data, error } = useApi(
    `/admin/patients?page=${page}&q=${encodeURIComponent(q.trim())}`,
    250,
  );
  return (
    <>
      <label className="mb-4">
        Rechercher par nom ou e-mail
        <input
          type="search"
          maxLength={255}
          value={q}
          onChange={(e) => {
            setQ(e.target.value);
            setPage(0);
          }}
        />
      </label>
      {error ? (
        <ErrorMessage message={error} />
      ) : !data ? (
        <LoadingSpinner />
      ) : data.totalElements === 0 ? (
        <p>Aucun patient trouvé.</p>
      ) : (
        <>
          <p>{data.totalElements} patient(s)</p>
          <ul>
            {data.content.map((p) => (
              <li key={p.id} className="py-3 border-t break-words">
                <p>
                  <strong>
                    {p.firstName} {p.lastName}
                  </strong>
                  {!p.enabled && <span className="text-red-700"> · Désactivé</span>}
                </p>
                <p>
                  {p.email} · {p.phone}
                  {p.city ? ` · ${p.city}` : ""} · inscrit le {date(p.createdAt)}
                </p>
              </li>
            ))}
          </ul>
          <Pages page={page} total={data.totalPages} onChange={setPage} />
        </>
      )}
    </>
  );
}

export default function AdminDashboardPage() {
  const [tab, setTab] = useState("requests");
  const [version, setVersion] = useState(0);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const { data: stats, error: statsError } = useApi("/admin/stats?v=" + version);

  async function act(id, action, message) {
    setBusy(true);
    setError("");
    setNotice("");
    try {
      await api.post(`/admin/doctors/${id}/${action}`);
      setNotice(message);
    } catch (e) {
      setError(problem(e));
    } finally {
      // Actualiser même après une erreur : la liste affichée n'est peut-être plus à jour.
      setVersion((v) => v + 1);
      setBusy(false);
    }
  }

  return (
    <>
      <h1>Tableau de bord</h1>
      <div className="grid sm:grid-cols-3 gap-4 mb-7">
        {[
          ["Demandes en attente", stats?.pendingDoctors],
          ["Médecins actifs", stats?.activeDoctors],
          ["Patients inscrits", stats?.patients],
        ].map(([label, value]) => (
          <section key={label} className="panel">
            <p>{label}</p>
            <p className="text-3xl">{value ?? "…"}</p>
          </section>
        ))}
      </div>

      <div className="flex flex-wrap gap-3 mb-5">
        {TABS.map(([key, label]) => (
          <button
            key={key}
            type="button"
            aria-pressed={tab === key}
            className={tab === key ? "btn" : "btn light !w-auto"}
            onClick={() => {
              setTab(key);
              setError("");
              setNotice("");
            }}
          >
            {label}
          </button>
        ))}
        <Link className="btn light !w-auto" to="/admin/specialites">
          Spécialités
        </Link>
      </div>

      <ErrorMessage message={error || statsError} />
      {notice && (
        <p role="status" className="text-teal-700 mb-4">
          {notice}
        </p>
      )}

      <section className="panel">
        {tab === "patients" ? (
          <Patients />
        ) : (
          <Doctors
            key={tab}
            pendingOnly={tab === "requests"}
            version={version}
            busy={busy}
            act={act}
          />
        )}
      </section>
    </>
  );
}
