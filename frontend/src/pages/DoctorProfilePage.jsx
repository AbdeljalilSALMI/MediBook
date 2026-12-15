import { Link, useLocation, useParams } from "react-router-dom";
import { ArrowLeft } from "lucide-react";
import { useApi } from "../hooks/useApi";
import DoctorCard from "../components/DoctorCard";
import SlotCalendar from "../components/SlotCalendar";
import { LoadingSpinner, ErrorMessage } from "../components/Common";
export default function DoctorProfilePage() {
  const { id } = useParams(),
    { state } = useLocation();
  const { data, error } = useApi("/doctors/" + encodeURIComponent(id));
  return (
    <>
      <Link className="flex gap-2 mb-7" to={"/doctors" + (state?.search || "")}>
        <ArrowLeft />
        Retour à la liste
      </Link>
      {error ? (
        <ErrorMessage message={error} />
      ) : !data ? (
        <LoadingSpinner />
      ) : (
        <>
          <div className="grid md:grid-cols-3 gap-6">
            <DoctorCard detail doctor={data.doctor} />
            <section className="panel md:col-span-2 space-y-5">
              <h2>Présentation</h2>
              <p>{data.biography || "Biographie non renseignée."}</p>
              <hr />
              <h2>Adresse professionnelle</h2>
              <p>
                {data.professionalAddress}, {data.doctor.city}
              </p>
            </section>
          </div>
          <SlotCalendar doctorId={id} />
        </>
      )}
    </>
  );
}
