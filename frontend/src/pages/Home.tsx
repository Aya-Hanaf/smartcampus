import { Link } from "react-router-dom";
import "./Home.css";

export default function Home() {
    return (
        <main className="wrap home">
            <h1 className="title">Besoin d’une salle ?</h1>
            <p className="lead">Trouvez une salle libre, réservez-la et gérez vos créneaux ici.</p>
            <Link to="/rooms" className="btn">Trouver une salle</Link>
        </main>
    );
}
