import { Navigate } from "react-router-dom";
import { useAuth } from "../context/AuthContext";
import { spaceOf } from "./roles";
export default function ProtectedRoute({ children, role }) {
  const { user } = useAuth();
  if (!user) return <Navigate to="/login" replace />;
  // US02 : un rôle qui n'a pas accès à cette page repart dans son propre espace.
  if (role && !user.roles?.includes(role))
    return <Navigate to={spaceOf(user.roles)} replace />;
  return children;
}
