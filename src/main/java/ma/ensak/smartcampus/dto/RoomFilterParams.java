package ma.ensak.smartcampus.dto;

import ma.ensak.smartcampus.model.RoomType;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Paramètres de filtre pour la recherche des salles.
 * Les filtres sont optionnels ; les deux bornes d'un créneau sont renseignées ensemble.
 */
public record RoomFilterParams(
        Integer capacity,
        Integer minCapacity,
        RoomType type,
        Long buildingId,
        List<String> equipment,
        String keyword,
        LocalDateTime start,
        LocalDateTime end
) {
}
