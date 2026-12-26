import { createContext, useContext, useEffect, useState } from "react";
import { api, setToken, setUnauthorizedHandler } from "../services/api";
const AuthContext = createContext(null);
export const useAuth = () => useContext(AuthContext);
export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  function logout() {
    setToken(null);
    setUser(null);
  }
  useEffect(() => {
    setUnauthorizedHandler(logout);
    return () => setUnauthorizedHandler(null);
  }, []);
  useEffect(() => {
    if (user) {
      const timer = setTimeout(logout, 1800000);
      return () => clearTimeout(timer);
    }
  }, [user]);
  async function login(values) {
    const { data: session } = await api.post("/auth/login", values);
    setToken(session.token);
    try {
      const { data: account } = await api.get("/auth/me");
      setUser(account);
      // US02 : le compte est renvoyé pour que la page ouvre l'espace du rôle.
      return account;
    } catch (e) {
      logout();
      throw e;
    }
  }
  return (
    <AuthContext.Provider value={{ user, login, logout }}>
      {children}
    </AuthContext.Provider>
  );
}
