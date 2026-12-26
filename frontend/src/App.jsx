import { Routes, Route, Link } from "react-router-dom";
import { Navbar, Footer } from "./layouts/Layout";
import Home from "./pages/Home";
import AuthPage from "./pages/AuthPage";
import DoctorsPage from "./pages/DoctorsPage";
import DoctorProfilePage from "./pages/DoctorProfilePage";
import AppointmentsPage from "./pages/AppointmentsPage";
import DoctorAvailabilityPage from "./pages/DoctorAvailabilityPage";
import AdminDashboardPage from "./pages/AdminDashboardPage";
import AdminSpecialtiesPage from "./pages/AdminSpecialtiesPage";
import SecretaryAppointmentPage from "./pages/SecretaryAppointmentPage";
import ProtectedRoute from "./routes/ProtectedRoute";
export default function App() {
  return (
    <>
      <Navbar />
      <main className="wrap">
        <Routes>
          <Route path="/" element={<Home />} />
          <Route
            path="/register"
            element={<AuthPage key="register" register />}
          />
          <Route path="/login" element={<AuthPage key="login" />} />
          <Route path="/doctors" element={<DoctorsPage />} />
          <Route path="/doctors/:id" element={<DoctorProfilePage />} />
          <Route
            path="/me"
            element={
              <ProtectedRoute role="PATIENT">
                <AppointmentsPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/mes-disponibilites"
            element={
              <ProtectedRoute role="DOCTOR">
                <DoctorAvailabilityPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/admin"
            element={
              <ProtectedRoute role="ADMIN">
                <AdminDashboardPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/admin/specialites"
            element={
              <ProtectedRoute role="ADMIN">
                <AdminSpecialtiesPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/secretariat/rendez-vous"
            element={
              <ProtectedRoute role="SECRETARY">
                <SecretaryAppointmentPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="*"
            element={
              <section className="form">
                <h1>404 · Page introuvable</h1>
                <Link to="/">Retour à l’accueil</Link>
              </section>
            }
          />
        </Routes>
      </main>
      <Footer />
    </>
  );
}
