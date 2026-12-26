import { useState } from "react";
import { Link } from "react-router-dom";
import { Pencil, Power, Plus, Trash2 } from "lucide-react";
import { useAuth } from "../context/AuthContext";
import { useApi } from "../hooks/useApi";
import { api, problem } from "../services/api";
import { LoadingSpinner, ErrorMessage } from "../components/Common";

const blank = { id: null, name: "", description: "", active: true };

export default function AdminSpecialtiesPage() {
  const { user } = useAuth();
  const [version, setVersion] = useState(0);
  const [form, setForm] = useState(blank);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const { data, error: loadError } = useApi("/admin/specialties?v=" + version);
  const isAdmin = (user?.roles || []).includes("ADMIN");
  const editing = form.id !== null;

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

  async function submit(e) {
    e.preventDefault();
    const body = { name: form.name, description: form.description, active: form.active };
    const done = editing
      ? await run(() => api.put("/admin/specialties/" + form.id, body), "Spécialité modifiée.")
      : await run(() => api.post("/admin/specialties", body), "Spécialité créée.");
    if (done) setForm(blank);
  }

  function edit(s) {
    setForm({ id: s.id, name: s.name, description: s.description || "", active: s.active });
    setError("");
    setNotice("");
  }

  if (!isAdmin)
    return (
      <>
        <h1>Spécialités</h1>
        <section className="panel">
          <p>
            Cette page est réservée aux administrateurs. Le compte {user?.email}{" "}
            n’a pas ce rôle.
          </p>
          <Link className="btn light mt-4" to="/doctors">
            Consulter l’annuaire des médecins
          </Link>
        </section>
      </>
    );

  return (
    <>
      <h1>Spécialités</h1>
      <section className="panel mb-7">
        <h2>Annuaire des spécialités</h2>
        <p>
          Une spécialité désactivée disparaît de l’annuaire public et du filtre
          des patients, mais reste attachée aux médecins qui l’exercent. Aucune
          spécialité n’est supprimée.
        </p>
      </section>

      <ErrorMessage message={error || loadError} />
      {notice && (
        <p role="status" className="text-teal-700 mb-4">
          {notice}
        </p>
      )}

      <section className="panel mb-7">
        <h2>{editing ? "Modifier la spécialité" : "Nouvelle spécialité"}</h2>
        <form onSubmit={submit} className="grid md:grid-cols-2 gap-4 mt-5">
          <label>
            Nom
            <input
              type="text"
              required
              maxLength={150}
              value={form.name}
              onChange={(e) => setForm({ ...form, name: e.target.value })}
            />
          </label>
          <label>
            Description (facultatif)
            <input
              type="text"
              maxLength={2000}
              value={form.description}
              onChange={(e) => setForm({ ...form, description: e.target.value })}
            />
          </label>
          <div className="flex flex-wrap gap-3 md:col-span-2">
            <button className="btn" disabled={busy}>
              {editing ? (
                <>
                  <Pencil size={18} />
                  Enregistrer
                </>
              ) : (
                <>
                  <Plus size={18} />
                  Ajouter
                </>
              )}
            </button>
            {editing && (
              <button
                type="button"
                className="btn light w-auto"
                disabled={busy}
                onClick={() => setForm(blank)}
              >
                Annuler
              </button>
            )}
          </div>
        </form>
      </section>

      <section className="panel">
        <h2>Liste</h2>
        {!data ? (
          <LoadingSpinner />
        ) : data.length === 0 ? (
          <p>Aucune spécialité enregistrée.</p>
        ) : (
          <ul>
            {data.map((s) => (
              <li
                key={s.id}
                className="flex flex-wrap items-center justify-between gap-3 py-3 border-t"
              >
                <span>
                  <strong>{s.name}</strong>
                  {s.description ? " · " + s.description : ""} ·{" "}
                  {s.doctors} médecin{s.doctors > 1 ? "s" : ""} ·{" "}
                  <span
                    className={
                      s.active ? "text-teal-700" : "text-red-700"
                    }
                  >
                    {s.active ? "active" : "désactivée"}
                  </span>
                </span>
                <span className="flex flex-wrap gap-4">
                  <button
                    type="button"
                    disabled={busy}
                    className="flex gap-2"
                    onClick={() => edit(s)}
                  >
                    <Pencil size={18} />
                    Modifier
                  </button>
                  {s.active ? (
                    <button
                      type="button"
                      disabled={busy}
                      className="flex gap-2"
                      onClick={() =>
                        run(
                          () => api.delete("/admin/specialties/" + s.id),
                          "Spécialité désactivée.",
                        )
                      }
                    >
                      <Trash2 size={18} />
                      Désactiver
                    </button>
                  ) : (
                    <button
                      type="button"
                      disabled={busy}
                      className="flex gap-2"
                      onClick={() =>
                        run(
                          () => api.post("/admin/specialties/" + s.id + "/activation"),
                          "Spécialité réactivée.",
                        )
                      }
                    >
                      <Power size={18} />
                      Réactiver
                    </button>
                  )}
                </span>
              </li>
            ))}
          </ul>
        )}
      </section>
    </>
  );
}
