package ma.ensak.smartcampus.service;

import ma.ensak.smartcampus.service.OccupationService.Rate;
import ma.ensak.smartcampus.service.OccupationService.Report;

import java.util.Locale;

public final class OccupationCsv {
    private OccupationCsv() {}

    /** SC-59 : export par salle pour un tableur configuré en français. */
    public static String writeRoomsForExcel(Report report) {
        StringBuilder csv = new StringBuilder("\uFEFF");
        csv.append("Salle;Bâtiment;Heures réservées;Taux d’occupation (%)\r\n");
        for (var room : report.rooms()) {
            var rate = room.rate();
            csv.append(text(room.roomName())).append(';')
                    .append(text(room.buildingName())).append(';')
                    .append(String.format(Locale.FRANCE, "%.2f", rate.bookedMinutes() / 60.0))
                    .append(';');
            if (rate.percent() != null) {
                csv.append(String.format(Locale.FRANCE, "%.2f", rate.percent()));
            }
            csv.append("\r\n");
        }
        return csv.toString();
    }

    public static String write(Report report) {
        StringBuilder csv = new StringBuilder("\uFEFF");
        csv.append("type,date_debut,date_fin,id,batiment,salle,active,minutes_reservees,"
                + "minutes_nominales,taux_pct,demandes,non_honorees,classement\r\n");
        for (var building : report.buildings()) {
            row(csv, report, "batiment", building.buildingId().toString(),
                    building.buildingName(), "", "", building.rate(), "", "", "");
        }
        for (var room : report.rooms()) {
            row(csv, report, "salle", room.roomId().toString(), room.buildingName(), room.roomName(),
                    Boolean.toString(room.active()), room.rate(), Long.toString(room.requests()),
                    Long.toString(room.noShows()), "");
        }
        int rank = 1;
        for (var room : report.topRooms()) {
            row(csv, report, "top", room.roomId().toString(), room.buildingName(), room.roomName(),
                    Boolean.toString(room.active()), room.rate(), Long.toString(room.requests()),
                    Long.toString(room.noShows()), Integer.toString(rank++));
        }
        row(csv, report, "total", "", "", "", "", null, "", Long.toString(report.noShows()), "");
        return csv.toString();
    }

    private static void row(StringBuilder csv, Report report, String type, String id,
                            String building, String room, String active, Rate rate,
                            String requests, String noShows, String rank) {
        csv.append(String.join(",", type, report.from().toString(), report.to().toString(), id,
                text(building), text(room), active,
                rate == null ? "" : String.format(Locale.ROOT, "%.2f", rate.bookedMinutes()),
                rate == null ? "" : Long.toString(rate.nominalMinutes()),
                rate == null || rate.percent() == null ? "" : String.format(Locale.ROOT, "%.2f", rate.percent()),
                requests, noShows, rank)).append("\r\n");
    }

    private static String text(String value) {
        String leading = value.stripLeading();
        // Un nom de salle est une donnée saisie, pas une formule de tableur.
        if ((!leading.isEmpty() && "=+-@＝＋－＠".indexOf(leading.charAt(0)) >= 0)
                || (!value.isEmpty() && "\t\r\n".indexOf(value.charAt(0)) >= 0)) {
            value = "'" + value;
        }
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }
}
