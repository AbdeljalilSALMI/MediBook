import { useState } from "react";
import { Link, useLocation, useNavigate } from "react-router-dom";
import { useAuth } from "../context/AuthContext";
import DoctorFields from "../components/DoctorFields";
import { api, problem } from "../services/api";
import { spaceOf } from "../routes/roles";
import { ErrorMessage } from "../components/Common";
const fields = [
  ["firstName", "Prénom", "text", "given-name", 100],
  ["lastName", "Nom", "text", "family-name", 100],
  ["phone", "Téléphone", "tel", "tel", 30],
  ["email", "Adresse e-mail", "email", "email", 255],
  ["password", "Mot de passe", "password", "current-password", 72],
  ["confirm", "Confirmer le mot de passe", "password", "new-password", 72],
];
export default function AuthPage({ register = false }) {
  const navigate = useNavigate(),
    { state } = useLocation(),
    { login } = useAuth();
  const [error, setError] = useState(""),
    [busy, setBusy] = useState(false),
    [doctor, setDoctor] = useState(false);
  const asDoctor = register && doctor;
  async function submit(e) {
    e.preventDefault();
    const { confirm, ...values } = Object.fromEntries(
      new FormData(e.currentTarget),
    );
    // La présentation est la seule information facultative.
    const { biography, ...required } = values;
    if (Object.values(required).some((v) => !v.trim()))
      return setError("Tous les champs sont obligatoires.");
    if (register && values.password !== confirm)
      return setError("Les mots de passe sont différents.");
    if (new TextEncoder().encode(values.password).length > 72)
      return setError("Le mot de passe dépasse 72 octets.");
    setBusy(true);
    setError("");
    try {
      if (register) {
        await api.post(asDoctor ? "/auth/register-doctor" : "/auth/register", values);
        navigate("/login", { replace: true, state: { created: true, doctor: asDoctor } });
      } else {
        const account = await login(values);
        // US02 : patient, médecin, secrétariat et administration n'arrivent pas au même endroit.
        navigate(spaceOf(account.roles), { replace: true });
      }
    } catch (e) {
      setError(problem(e));
    } finally {
      setBusy(false);
    }
  }
  return (
    <section className="panel form">
      <h1>{register ? "Créer mon compte" : "Connexion"}</h1>
      {state?.created && (
        <p role="status" className="text-teal-700 mb-4">
          {state.doctor
            ? "Demande envoyée. Vous pourrez vous connecter dès que l’administrateur l’aura acceptée."
            : "Compte créé avec succès. Vous pouvez vous connecter."}
        </p>
      )}
      {register && (
        <div role="group" aria-label="Type de compte" className="grid grid-cols-2 gap-3 mb-5">
          {[
            [false, "Patient"],
            [true, "Médecin"],
          ].map(([value, label]) => (
            <button
              key={label}
              type="button"
              aria-pressed={doctor === value}
              className={doctor === value ? "btn" : "btn light"}
              onClick={() => {
                setDoctor(value);
                setError("");
              }}
            >
              {label}
            </button>
          ))}
        </div>
      )}
      {asDoctor && (
        <p className="mb-4">
          Votre compte sera activé après vérification de vos informations par
          l’administrateur.
        </p>
      )}
      <form onSubmit={submit} className="space-y-4">
        {fields
          .filter(([key]) => register || ["password", "email"].includes(key))
          .map(([key, label, type, auto, max]) => (
            <label key={key}>
              {label}
              <input
                name={key}
                type={type}
                autoComplete={
                  register && key === "password" ? "new-password" : auto
                }
                required
                maxLength={max}
                minLength={register && type === "password" ? 8 : 1}
                pattern={
                  type === "tel"
                    ? "(?=.*[0-9])[+0-9 \\(\\)\\-]{6,30}"
                    : undefined
                }
                title={
                  type === "tel"
                    ? "6 à 30 caractères, chiffres et séparateurs usuels"
                    : undefined
                }
              />
              {register && key === "password" && (
                <small>8 caractères minimum, 72 octets maximum.</small>
              )}
            </label>
          ))}
        {asDoctor && <DoctorFields />}
        <ErrorMessage message={error} />
        <button disabled={busy} className="btn w-full">
          {busy
            ? "Veuillez patienter…"
            : register
              ? asDoctor
                ? "Envoyer ma demande"
                : "Créer mon compte"
              : "Se connecter"}
        </button>
      </form>
      <Link
        className="block text-center mt-5"
        to={register ? "/login" : "/register"}
      >
        {register ? "Déjà inscrit ? Se connecter" : "Créer un compte"}
      </Link>
    </section>
  );
}
