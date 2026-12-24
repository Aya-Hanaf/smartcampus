package ma.ensak.smartcampus.service;

/** SC-47 : salle libre équivalente proposée à l'utilisateur dont la réservation est annulée ou refusée. */
public record AlternativeRoom(Long roomId, String name, String buildingName, int capacity) {
}