// US02 : chaque rôle a un espace d'accueil après la connexion.
export const SPACES = {
  PATIENT: "/me",
  DOCTOR: "/mes-disponibilites",
  SECRETARY: "/secretariat/rendez-vous",
  ADMIN: "/admin/specialites",
};
export const LABELS = {
  PATIENT: "Patient",
  DOCTOR: "Médecin",
  SECRETARY: "Secrétariat",
  ADMIN: "Administration",
};
export const spaceOf = (roles = []) =>
  roles.map((role) => SPACES[role]).find(Boolean) || "/";
