import { Link, NavLink } from "react-router-dom";
import { HeartPulse, LogOut, UserRound } from "lucide-react";
import { useAuth } from "../context/AuthContext";
function Brand() {
  return (
    <Link className="brand" to="/">
      <HeartPulse size={34} strokeWidth={2.4} />
      <span>
        Medi<b>Book</b>
      </span>
    </Link>
  );
}
export function Navbar() {
  const { user, logout } = useAuth();
  return (
    <header>
      <div className="wrap flex flex-wrap items-center justify-between gap-4 py-5">
        <Brand />
        <nav className="flex flex-wrap gap-x-7 gap-y-2 max-md:order-last max-md:w-full">
          <NavLink to="/">Accueil</NavLink>
          <NavLink to="/doctors">Médecins</NavLink>
          {user?.roles?.includes("DOCTOR") && (
            <NavLink to="/mes-disponibilites">Mes disponibilités</NavLink>
          )}
          {user?.roles?.includes("ADMIN") && (
            <NavLink to="/admin/specialites">Spécialités</NavLink>
          )}
          {user?.roles?.includes("SECRETARY") && (
            <NavLink to="/secretariat/rendez-vous">Créer un rendez-vous</NavLink>
          )}
        </nav>
        <div className="flex items-center gap-4">
          {user ? (
            <>
              <Link to="/me" className="flex gap-2">
                <UserRound />
                {user.firstName}
              </Link>
              <button
                aria-label="Déconnexion"
                title="Déconnexion"
                onClick={logout}
              >
                <LogOut />
              </button>
            </>
          ) : (
            <>
              <Link to="/login">Connexion</Link>
              <Link className="btn" to="/register">
                Inscription
              </Link>
            </>
          )}
        </div>
      </div>
    </header>
  );
}
export function Footer() {
  return (
    <footer>
      <div className="wrap flex flex-wrap justify-between items-center gap-4">
        <Brand />
        <span>Annuaire médical · Maroc</span>
      </div>
    </footer>
  );
}
