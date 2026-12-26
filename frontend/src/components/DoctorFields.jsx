import { useApi } from "../hooks/useApi";
import { ErrorMessage } from "./Common";

// Informations professionnelles demandées à un médecin lors de son inscription.
export default function DoctorFields() {
  const { data: specialties, error } = useApi("/specialties");
  return (
    <>
      <label>
        Spécialité
        <select name="specialtyId" required defaultValue="">
          <option value="" disabled>
            Choisir une spécialité
          </option>
          {specialties?.map((s) => (
            <option key={s.id} value={s.id}>
              {s.name}
            </option>
          ))}
        </select>
      </label>
      <ErrorMessage message={error} />
      <label>
        Numéro d’inscription à l’Ordre des médecins
        <input name="licenseNumber" required maxLength={50} />
      </label>
      <label>
        Adresse du cabinet
        <input
          name="professionalAddress"
          autoComplete="street-address"
          required
          maxLength={255}
        />
      </label>
      <label>
        Ville
        <input name="city" autoComplete="address-level2" required maxLength={100} />
      </label>
      <label>
        Tarif de consultation (MAD)
        <input
          name="consultationPrice"
          type="number"
          min="0"
          max="99999999"
          step="0.01"
          required
        />
      </label>
      <label>
        Années d’expérience
        <input name="yearsOfExperience" type="number" min="0" max="70" required />
      </label>
      <label>
        Présentation (facultatif)
        <textarea name="biography" maxLength={2000} rows={4} />
      </label>
    </>
  );
}
